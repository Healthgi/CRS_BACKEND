package com.example.crs.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Per-office rebuild: temp tables on one connection, DELETE, then final INSERT only in monthly (+ optional
 * {@code submissionclaim.tableid}) chunks — never one full-office INSERT.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ActivityReportOfficeWriter {

    private static final String DELETE_BY_OFFICE = "DELETE FROM crs.activity_report WHERE OfficeID = ?";

    private static final String AND_MONTH_CLAIM =
            " AND YEAR("
                    + ActivityReportOfficeSqlFragments.parseDateTime("sc.SubmissionTransactionDate")
                    + ") = ? AND MONTH("
                    + ActivityReportOfficeSqlFragments.parseDateTime("sc.SubmissionTransactionDate")
                    + ") = ? ";

    private static final String AND_TABLEID_RANGE = """
                  AND sc.tableid >= ?
                  AND sc.tableid <= ?
                """;

    private static final String AND_NULL_SUBMISSION_DATE = """
                  AND (sc.SubmissionTransactionDate IS NULL OR TRIM(sc.SubmissionTransactionDate) = '')
                """;

    private final JdbcTemplate jdbcTemplate;

    /** When a calendar month has more than this many submissionclaim rows, split that month by {@code tableid} ranges. */
    @Value("${activity-report.per-office-monthly-insert-threshold:50000}")
    private int maxRowsPerInsertBatch;

    public int generateOfficeReport(long officeId) {
        return generateOfficeReport(officeId, null, 0, 0, 0);
    }

    public int generateOfficeReport(
            long officeId,
            ActivityReportGenerationProgress progress,
            int officeIndexOneBased,
            int totalOffices,
            int cumulativeInsertedBeforeThisOffice) {
        ActivityReportTempTableNames t = ActivityReportTempTableNames.forOffice(officeId);
        return jdbcTemplate.execute((ConnectionCallback<Integer>) con -> {
            int officeInserted = 0;
            try {
                safeDrop(con, t);

                runPrepared(con, ActivityReportOfficeSqlFragments.createSubRanked(t), ps -> ps.setLong(1, officeId));
                execute(con, ActivityReportOfficeSqlFragments.indexSubRankedTableid(t));
                execute(con, ActivityReportOfficeSqlFragments.indexSubRankedClaimNorm(t));
                execute(con, ActivityReportOfficeSqlFragments.backfillNullSubmissionDates(t));

                execute(con, ActivityReportOfficeSqlFragments.createValidFirstSubmission(t));
                execute(con, ActivityReportOfficeSqlFragments.indexValidFirstSubmissionNorm(t));
                execute(con, ActivityReportOfficeSqlFragments.createValidSubmissionActivities(t));
                execute(con, ActivityReportOfficeSqlFragments.indexValidSubmissionActivitiesKeys(t));
                execute(con, ActivityReportOfficeSqlFragments.createSupersededFirstSubmissions(t));
                execute(con, ActivityReportOfficeSqlFragments.indexSupersededFirstSubmissionsPk(t));
                runPrepared(con, ActivityReportOfficeSqlFragments.createRemittanceClaimScore(t),
                        ps -> ps.setLong(1, officeId));
                execute(con, ActivityReportOfficeSqlFragments.indexRemittanceClaimScorePk(t));

                execute(con, ActivityReportOfficeSqlFragments.createDiagnosisAgg(t));
                execute(con, ActivityReportOfficeSqlFragments.indexDiagnosisClaimId(t));

                execute(con, ActivityReportOfficeSqlFragments.createMultiSubActivities(t));
                execute(con, ActivityReportOfficeSqlFragments.indexMultiSubActivitiesKeys(t));

                execute(con, ActivityReportOfficeSqlFragments.createCorrectionActivities(t));
                execute(con, ActivityReportOfficeSqlFragments.indexCorrectionActivitiesKeys(t));
                execute(con, ActivityReportOfficeSqlFragments.createCorrectionInvoices(t));
                execute(con, ActivityReportOfficeSqlFragments.indexCorrectionInvoicesNorm(t));

                execute(con, ActivityReportOfficeSqlFragments.createReconciliationActivities(t));
                execute(con, ActivityReportOfficeSqlFragments.indexReconciliationActivitiesKeys(t));
                execute(con, ActivityReportOfficeSqlFragments.createReconciliationInvoices(t));
                execute(con, ActivityReportOfficeSqlFragments.indexReconciliationInvoicesNorm(t));

                execute(con, ActivityReportOfficeSqlFragments.createInvoiceNorms(t));
                execute(con, ActivityReportOfficeSqlFragments.indexInvoiceNorms(t));
                execute(con, ActivityReportOfficeSqlFragments.createRemittanceDeduped(t));
                execute(con, ActivityReportOfficeSqlFragments.indexRemittanceDedupedKeys(t));
                runPrepared(con, ActivityReportOfficeSqlFragments.createRemittanceActivityDenials(t),
                        ps -> ps.setLong(1, officeId));
                execute(con, ActivityReportOfficeSqlFragments.indexRemittanceActivityDenialsKeys(t));
                execute(con, ActivityReportOfficeSqlFragments.createRemittanceMapped(t));
                execute(con, ActivityReportOfficeSqlFragments.createRemittanceSummary(t));
                execute(con, ActivityReportOfficeSqlFragments.indexRemittanceSummaryKeys(t));

                execute(con, ActivityReportOfficeSqlFragments.createSubmissionHasRemittance(t));
                execute(con, ActivityReportOfficeSqlFragments.indexSubmissionHasRemittancePk(t));

                execute(con, ActivityReportOfficeSqlFragments.createRemittanceCount(t));
                execute(con, ActivityReportOfficeSqlFragments.indexRemittanceCountNorm(t));

                execute(con, ActivityReportOfficeSqlFragments.createChainSummary(t));
                execute(con, ActivityReportOfficeSqlFragments.indexChainSummaryJoin(t));

                runPrepared(con, ActivityReportOfficeSqlFragments.createInvoiceRemitFirst(t),
                        ps -> ps.setLong(1, officeId));
                execute(con, ActivityReportOfficeSqlFragments.indexInvoiceRemitFirstNorm(t));

                runPrepared(con, ActivityReportOfficeSqlFragments.createRemitActivitySummary(t),
                        ps -> ps.setLong(1, officeId));
                execute(con, ActivityReportOfficeSqlFragments.indexRemitActivitySummaryKeys(t));

                runPrepared(con, DELETE_BY_OFFICE, ps -> ps.setLong(1, officeId));

                int maxBatch = maxRowsPerInsertBatch <= 0 ? Integer.MAX_VALUE : maxRowsPerInsertBatch;

                officeInserted += insertAllCalendarMonths(
                        con,
                        t,
                        progress,
                        officeId,
                        officeIndexOneBased,
                        totalOffices,
                        cumulativeInsertedBeforeThisOffice,
                        maxBatch);

                officeInserted += insertNullOrBlankSubmissionDateRows(
                        con,
                        t,
                        progress,
                        officeId,
                        officeIndexOneBased,
                        totalOffices,
                        cumulativeInsertedBeforeThisOffice + officeInserted,
                        maxBatch);

                officeInserted += insertRemittanceSourcedRows(
                        con,
                        t,
                        progress,
                        officeId,
                        officeIndexOneBased,
                        totalOffices,
                        cumulativeInsertedBeforeThisOffice + officeInserted);

                int duplicatesRemoved = runPreparedUpdate(
                        con, ActivityReportOfficeSqlFragments.deleteDuplicateInvoiceActivityRows(), officeId);
                if (duplicatesRemoved > 0) {
                    log.info(
                            "Activity report office {}: removed {} duplicate invoice+activity rows (later submission dates)",
                            officeId,
                            duplicatesRemoved);
                    officeInserted -= duplicatesRemoved;
                }

                int encounterTypesMapped = runPreparedUpdate(
                        con, ActivityReportOfficeSqlFragments.populateEncounterTypeFieldsForOffice(), officeId);
                if (encounterTypesMapped > 0) {
                    log.debug(
                            "Activity report office {}: mapped encounter_type_description/patient_type for {} rows",
                            officeId,
                            encounterTypesMapped);
                }
            } finally {
                safeDrop(con, t);
            }
            return officeInserted;
        });
    }

    private int insertAllCalendarMonths(
            Connection con,
            ActivityReportTempTableNames t,
            ActivityReportGenerationProgress progress,
            long officeId,
            int officeIndexOneBased,
            int totalOffices,
            int cumulativeInsertedBeforeThisOffice,
            int maxBatch)
            throws SQLException {
        int total = 0;
        try (Statement st = con.createStatement();
                ResultSet rs = st.executeQuery(ActivityReportOfficeSqlFragments.distinctSubmissionMonths(t))) {
            while (rs.next()) {
                if (rs.getObject("cy") == null || rs.getObject("cm") == null) {
                    continue;
                }
                int cy = rs.getInt("cy");
                int cm = rs.getInt("cm");
                total += insertOneMonthWithOptionalTidBatches(
                        con,
                        t,
                        cy,
                        cm,
                        progress,
                        officeId,
                        officeIndexOneBased,
                        totalOffices,
                        cumulativeInsertedBeforeThisOffice + total,
                        maxBatch);
            }
        }
        return total;
    }

    private int insertOneMonthWithOptionalTidBatches(
            Connection con,
            ActivityReportTempTableNames t,
            int cy,
            int cm,
            ActivityReportGenerationProgress progress,
            long officeId,
            int officeIndexOneBased,
            int totalOffices,
            int cumulativeBase,
            int maxBatch)
            throws SQLException {
        long cnt = countForMonth(con, t, cy, cm);
        if (cnt == 0) {
            return 0;
        }
        String ym = String.format("%04d-%02d", cy, cm);
        if (cnt <= maxBatch) {
            notifyChunk(progress, officeId, officeIndexOneBased, totalOffices, ym, cumulativeBase);
            int n = runInsertWhere(con, t, AND_MONTH_CLAIM, new Object[] {cy, cm});
            if (progress != null) {
                progress.setCumulativeInserted(cumulativeBase + n);
            }
            return n;
        }

        long minTid;
        long maxTid;
        boolean rangeOk;
        try (PreparedStatement ps = con.prepareStatement(ActivityReportOfficeSqlFragments.minMaxTableIdForMonth(t))) {
            ps.setInt(1, cy);
            ps.setInt(2, cm);
            try (ResultSet rs = ps.executeQuery()) {
                rangeOk = rs.next();
                minTid = rangeOk ? rs.getLong(1) : 0L;
                boolean minNull = rangeOk && rs.wasNull();
                maxTid = rangeOk ? rs.getLong(2) : 0L;
                boolean maxNull = rangeOk && rs.wasNull();
                if (!rangeOk || minNull || maxNull || minTid > maxTid) {
                    notifyChunk(progress, officeId, officeIndexOneBased, totalOffices, ym + " (single, no tableid range)", cumulativeBase);
                    int n = runInsertWhere(con, t, AND_MONTH_CLAIM, new Object[] {cy, cm});
                    if (progress != null) {
                        progress.setCumulativeInserted(cumulativeBase + n);
                    }
                    return n;
                }
            }
        }

        int batches = (int) Math.ceil(cnt / (double) maxBatch);
        batches = Math.max(1, batches);
        long span = maxTid - minTid + 1;
        int inserted = 0;
        for (int b = 0; b < batches; b++) {
            long lo = minTid + (span * b) / batches;
            long hi = (b == batches - 1) ? maxTid : minTid + (span * (b + 1)) / batches - 1;
            if (hi < lo) {
                hi = lo;
            }
            String label = String.format("%s tableid %d-%d (%d/%d)", ym, lo, hi, b + 1, batches);
            notifyChunk(progress, officeId, officeIndexOneBased, totalOffices, label, cumulativeBase + inserted);
            int k = runInsertWhere(
                    con, t, AND_MONTH_CLAIM + AND_TABLEID_RANGE, new Object[] {cy, cm, lo, hi});
            inserted += k;
            if (progress != null) {
                progress.setCumulativeInserted(cumulativeBase + inserted);
            }
        }
        return inserted;
    }

    private int insertNullOrBlankSubmissionDateRows(
            Connection con,
            ActivityReportTempTableNames t,
            ActivityReportGenerationProgress progress,
            long officeId,
            int officeIndexOneBased,
            int totalOffices,
            int cumulativeBase,
            int maxBatch)
            throws SQLException {
        long cnt;
        try (Statement st = con.createStatement();
                ResultSet rs = st.executeQuery(ActivityReportOfficeSqlFragments.countSubRankedNullSubmissionDate(t))) {
            rs.next();
            cnt = rs.getLong(1);
        }
        if (cnt == 0) {
            return 0;
        }
        if (cnt <= maxBatch) {
            notifyChunk(
                    progress,
                    officeId,
                    officeIndexOneBased,
                    totalOffices,
                    "NULL_OR_BLANK_SUBMISSION_DATE",
                    cumulativeBase);
            int n = runInsertWhere(con, t, AND_NULL_SUBMISSION_DATE, new Object[] {});
            if (progress != null) {
                progress.setCumulativeInserted(cumulativeBase + n);
            }
            return n;
        }

        long minTid;
        long maxTid;
        try (Statement st = con.createStatement();
                ResultSet rs = st.executeQuery(ActivityReportOfficeSqlFragments.minMaxTableIdNullSubmissionDate(t))) {
            if (!rs.next()) {
                notifyChunk(
                        progress,
                        officeId,
                        officeIndexOneBased,
                        totalOffices,
                        "NULL_OR_BLANK_SUBMISSION_DATE (single)",
                        cumulativeBase);
                int n = runInsertWhere(con, t, AND_NULL_SUBMISSION_DATE, new Object[] {});
                if (progress != null) {
                    progress.setCumulativeInserted(cumulativeBase + n);
                }
                return n;
            }
            minTid = rs.getLong(1);
            boolean minNull = rs.wasNull();
            maxTid = rs.getLong(2);
            boolean maxNull = rs.wasNull();
            if (minNull || maxNull || minTid > maxTid) {
                notifyChunk(
                        progress,
                        officeId,
                        officeIndexOneBased,
                        totalOffices,
                        "NULL_OR_BLANK_SUBMISSION_DATE (single)",
                        cumulativeBase);
                int n = runInsertWhere(con, t, AND_NULL_SUBMISSION_DATE, new Object[] {});
                if (progress != null) {
                    progress.setCumulativeInserted(cumulativeBase + n);
                }
                return n;
            }
        }

        int batches = (int) Math.ceil(cnt / (double) maxBatch);
        batches = Math.max(1, batches);
        long span = maxTid - minTid + 1;
        int inserted = 0;
        for (int b = 0; b < batches; b++) {
            long lo = minTid + (span * b) / batches;
            long hi = (b == batches - 1) ? maxTid : minTid + (span * (b + 1)) / batches - 1;
            if (hi < lo) {
                hi = lo;
            }
            String label = String.format("NULL_OR_BLANK_SUBMISSION_DATE tableid %d-%d (%d/%d)", lo, hi, b + 1, batches);
            notifyChunk(progress, officeId, officeIndexOneBased, totalOffices, label, cumulativeBase + inserted);
            int k = runInsertWhere(
                    con, t, AND_NULL_SUBMISSION_DATE + AND_TABLEID_RANGE, new Object[] {lo, hi});
            inserted += k;
            if (progress != null) {
                progress.setCumulativeInserted(cumulativeBase + inserted);
            }
        }
        return inserted;
    }

    private int insertRemittanceSourcedRows(
            Connection con,
            ActivityReportTempTableNames t,
            ActivityReportGenerationProgress progress,
            long officeId,
            int officeIndexOneBased,
            int totalOffices,
            int cumulativeBase)
            throws SQLException {
        long cnt;
        try (Statement st = con.createStatement();
                ResultSet rs = st.executeQuery(
                        ActivityReportOfficeSqlFragments.countRemittanceSourcedInvoices(t))) {
            rs.next();
            cnt = rs.getLong(1);
        }
        if (cnt == 0) {
            return 0;
        }
        notifyChunk(
                progress,
                officeId,
                officeIndexOneBased,
                totalOffices,
                "REMITTANCE_SOURCED (" + cnt + " invoices)",
                cumulativeBase);
        int inserted;
        try (PreparedStatement ps = con.prepareStatement(
                ActivityReportOfficeSqlFragments.insertActivityReportRemittanceSourced(t))) {
            ps.setLong(1, officeId);
            inserted = ps.executeUpdate();
        }
        if (progress != null) {
            progress.setCumulativeInserted(cumulativeBase + inserted);
        }
        if (inserted > 0) {
            log.info(
                    "Activity report office {}: inserted {} remittance-sourced rows (first remit pre-dates first submission in DB)",
                    officeId,
                    inserted);
        }
        return inserted;
    }

    private static void notifyChunk(
            ActivityReportGenerationProgress progress,
            long officeId,
            int officeIndexOneBased,
            int totalOffices,
            String chunkLabel,
            int globalCumulativeInserted) {
        if (progress != null) {
            progress.onInsertChunk(officeId, officeIndexOneBased, totalOffices, chunkLabel, globalCumulativeInserted);
        }
    }

    private static long countForMonth(Connection con, ActivityReportTempTableNames t, int cy, int cm)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(ActivityReportOfficeSqlFragments.countSubRankedForMonth(t))) {
            ps.setInt(1, cy);
            ps.setInt(2, cm);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static int runInsertWhere(Connection con, ActivityReportTempTableNames t, String whereAppend, Object[] params)
            throws SQLException {
        String sql = ActivityReportOfficeSqlFragments.insertActivityReport(t, whereAppend);
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            return ps.executeUpdate();
        }
    }

    private void safeDrop(Connection con, ActivityReportTempTableNames t) {
        try (Statement st = con.createStatement()) {
            st.executeUpdate(ActivityReportOfficeSqlFragments.dropAll(t));
        } catch (SQLException ex) {
            log.debug("Temp table drop (optional): {}", ex.getMessage());
        }
    }

    private static void execute(Connection con, String sql) throws SQLException {
        try (Statement st = con.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    @FunctionalInterface
    private interface PreparedBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private static void runPrepared(Connection con, String sql, PreparedBinder binder) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            binder.bind(ps);
            ps.executeUpdate();
        }
    }

    private static int runPreparedUpdate(Connection con, String sql, long officeId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setLong(1, officeId);
            return ps.executeUpdate();
        }
    }
}
