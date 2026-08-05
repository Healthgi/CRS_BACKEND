package com.example.crs.service;

/**
 * SQL for per-office activity report build using indexed temporary tables (single DB session).
 */
public final class ActivityReportOfficeSqlFragments {

    private ActivityReportOfficeSqlFragments() {}

    /**
     * Parse heterogeneous date/time text (ISO, dd/MM/yyyy with optional seconds). Uses REGEXP guards so strict-mode
     * {@code STR_TO_DATE} is never called with a non-matching format (unlike {@code COALESCE}, which still evaluates
     * every argument and can raise error 1411).
     */
    public static String parseDateTime(String column) {
        return caseWhenStrToDate(column);
    }

    private static String caseWhenStrToDate(String column) {
        String p = "%";
        String col = "TRIM(" + column + ")";
        return "CASE "
                + "WHEN " + col + " REGEXP '^[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}:[0-9]{2}' "
                + "THEN STR_TO_DATE(" + col + ", '" + p + "Y-" + p + "m-" + p + "d " + p + "H:" + p + "i:" + p + "s') "
                + "WHEN " + col + " REGEXP '^[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}' "
                + "THEN STR_TO_DATE(" + col + ", '" + p + "Y-" + p + "m-" + p + "d " + p + "H:" + p + "i') "
                + "WHEN " + col + " REGEXP '^[0-9]{4}-[0-9]{2}-[0-9]{2}' "
                + "THEN STR_TO_DATE(" + col + ", '" + p + "Y-" + p + "m-" + p + "d') "
                + "WHEN " + col + " REGEXP '^[0-9]{1,2}/[0-9]{1,2}/[0-9]{4} [0-9]{1,2}:[0-9]{2}:[0-9]{2}' "
                + "THEN STR_TO_DATE(" + col + ", '" + p + "d/" + p + "m/" + p + "Y " + p + "H:" + p + "i:" + p + "s') "
                + "WHEN " + col + " REGEXP '^[0-9]{1,2}/[0-9]{1,2}/[0-9]{4} [0-9]{1,2}:[0-9]{2}' "
                + "THEN STR_TO_DATE(" + col + ", '" + p + "d/" + p + "m/" + p + "Y " + p + "H:" + p + "i') "
                + "WHEN " + col + " REGEXP '^[0-9]{1,2}/[0-9]{1,2}/[0-9]{4}' "
                + "THEN STR_TO_DATE(" + col + ", '" + p + "d/" + p + "m/" + p + "Y') "
                + "ELSE NULL END";
    }

    public static String dropAll(ActivityReportTempTableNames n) {
        return "DROP TEMPORARY TABLE IF EXISTS "
                + n.cs() + ", " + n.rc() + ", " + n.rs() + ", " + n.rm() + ", " + n.rd() + ", " + n.rscr()
                + ", " + n.inv() + ", " + n.vsact() + ", " + n.fsup() + ", " + n.vsub()
                + ", " + n.da() + ", " + n.sr()
                + ", "                 + n.irf() + ", " + n.rsa() + ", " + n.msa() + ", " + n.shr()
                + ", " + n.cact() + ", " + n.cinvc() + ", " + n.react() + ", " + n.rinvc() + ", " + n.rad();
    }

    /**
     * Invoices with 2+ first submissions (no resubmission type): winning row is the latest by transaction date
     * (tie-break highest {@code tableid}). Remittances are paired via {@code ReceiverID} = {@code sender_id}.
     */
    public static String createValidFirstSubmission(ActivityReportTempTableNames t) {
        String pSub = parseDateTime("sc.SubmissionTransactionDate");
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    ranked.claim_invoice_norm AS invoice_norm,
                    ranked.tableid AS valid_sub_pk,
                    ranked.ReceiverID AS valid_receiver_id
                FROM (
                    SELECT
                        sc.claim_invoice_norm,
                        sc.tableid,
                        sc.ReceiverID,
                        ROW_NUMBER() OVER (
                            PARTITION BY sc.claim_invoice_norm
                            ORDER BY %s DESC, sc.tableid DESC
                        ) AS rn,
                        COUNT(*) OVER (PARTITION BY sc.claim_invoice_norm) AS first_sub_count
                    FROM %s sc
                    WHERE LOWER(COALESCE(sc.ResubmissionType, '')) = ''
                ) ranked
                WHERE ranked.rn = 1
                  AND ranked.first_sub_count > 1
                """
                .formatted(t.vsub(), pSub, t.sr());
    }

    public static String indexValidFirstSubmissionNorm(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_vsub_norm ON " + t.vsub() + " (invoice_norm)";
    }

    /** Activities on the winning first submission for duplicate-first invoices. */
    public static String createValidSubmissionActivities(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    v.invoice_norm AS invoice_norm,
                    sa.ActivityID AS ActivityID
                FROM %s v
                JOIN crs.submissionactivity sa
                    ON sa.ClaimID = v.valid_sub_pk
                """
                .formatted(t.vsact(), t.vsub());
    }

    public static String indexValidSubmissionActivitiesKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_vsact_keys ON " + t.vsact() + " (invoice_norm, ActivityID)";
    }

    /** Superseded (earlier) first submissions to exclude from the activity report. */
    public static String createSupersededFirstSubmissions(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT sc.tableid AS superseded_pk
                FROM %s sc
                JOIN %s v
                    ON v.invoice_norm = sc.claim_invoice_norm
                WHERE LOWER(COALESCE(sc.ResubmissionType, '')) = ''
                  AND sc.tableid <> v.valid_sub_pk
                """
                .formatted(t.fsup(), t.sr(), t.vsub());
    }

    public static String indexSupersededFirstSubmissionsPk(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_fsup_pk ON " + t.fsup() + " (superseded_pk)";
    }

    /**
     * Per remittance claim, count of activities that match the valid first submission (duplicate-first invoices).
     * Only remittance headers whose {@code sender_id} matches the valid submission {@code ReceiverID} qualify.
     */
    public static String createRemittanceClaimScore(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    c.id AS claim_pk,
                    v.invoice_norm AS invoice_norm,
                    COUNT(va.ActivityID) AS valid_act_count
                FROM %s v
                JOIN crs.claims c
                    ON v.invoice_norm = LOWER(TRIM(c.claim_id))
                JOIN crs.claim_activities ca
                    ON ca.claim_id = c.id
                JOIN crs.remittance_header rh
                    ON rh.id = c.remittance_header_id
                LEFT JOIN %s va
                    ON va.invoice_norm = v.invoice_norm
                   AND va.ActivityID = ca.activity_id
                WHERE rh.office_id = ?
                  AND TRIM(rh.sender_id) = TRIM(v.valid_receiver_id)
                GROUP BY c.id, v.invoice_norm
                """
                .formatted(t.rscr(), t.vsub(), t.vsact());
    }

    public static String indexRemittanceClaimScorePk(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_rscr_pk ON " + t.rscr() + " (claim_pk)";
    }

    /** Distinct normalized invoice ids for this office build (avoids reopening {@code sr} in later queries). */
    public static String createInvoiceNorms(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT DISTINCT claim_invoice_norm AS invoice_norm
                FROM %s
                """
                .formatted(t.inv(), t.sr());
    }

    public static String indexInvoiceNorms(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_inv_norm ON " + t.inv() + " (invoice_norm)";
    }

    /**
     * Invoice-level payment-reference dedup: same (invoice, activity, payment_reference, payment_amount)
     * keeps only the earliest remittance by transaction date.
     */
    public static String createRemittanceDeduped(ActivityReportTempTableNames t) {
        String pRemit = parseDateTime("rh.transaction_date");
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    ded.claim_id,
                    ded.invoice_norm,
                    ded.activity_id,
                    ded.IDPayer,
                    ded.payment_reference,
                    ded.comments,
                    ded.settlement_date,
                    ded.RemittanceTransactionDate,
                    ded.transaction_id,
                    ded.payment_amount,
                    ded.net_amount,
                    ded.denial_code,
                    ded.prior_authorization_id,
                    CASE
                        WHEN ded.payment_reference IS NULL
                          OR TRIM(ded.payment_reference) = ''
                          OR ded.dup_rn = 1
                            THEN 1
                        ELSE 0
                    END AS keep_for_payment
                FROM (
                    SELECT
                        c.claim_id AS claim_id,
                        inv.invoice_norm AS invoice_norm,
                        ca.activity_id AS activity_id,
                        c.payer_id AS IDPayer,
                        c.payment_reference AS payment_reference,
                        c.comments AS comments,
                        c.settlement_date AS settlement_date,
                        rh.transaction_date AS RemittanceTransactionDate,
                        rh.transaction_id AS transaction_id,
                        ca.payment_amount AS payment_amount,
                        ca.net_amount AS net_amount,
                        COALESCE(NULLIF(TRIM(ca.denial_code), ''), NULLIF(TRIM(c.denial_code), '')) AS denial_code,
                        ca.prior_authorization_id AS prior_authorization_id,
                        ROW_NUMBER() OVER (
                            PARTITION BY inv.invoice_norm, ca.activity_id,
                                         TRIM(c.payment_reference),
                                         COALESCE(ca.payment_amount, 0)
                            ORDER BY COALESCE(rscr.valid_act_count, 0) DESC,
                                     %s ASC, c.id ASC
                        ) AS dup_rn
                    FROM %s inv
                    JOIN crs.claims c
                        ON inv.invoice_norm = LOWER(TRIM(c.claim_id))
                    JOIN crs.claim_activities ca
                        ON ca.claim_id = c.id
                    JOIN crs.remittance_header rh
                        ON rh.id = c.remittance_header_id
                    LEFT JOIN %s vsub
                        ON vsub.invoice_norm = inv.invoice_norm
                    LEFT JOIN %s vsact
                        ON vsact.invoice_norm = inv.invoice_norm
                       AND vsact.ActivityID = ca.activity_id
                    LEFT JOIN %s rscr
                        ON rscr.claim_pk = c.id
                    WHERE (vsub.invoice_norm IS NULL
                       OR (vsact.ActivityID IS NOT NULL
                           AND TRIM(rh.sender_id) = TRIM(vsub.valid_receiver_id)))
                ) ded
                """
                .formatted(t.rd(), pRemit, t.inv(), t.vsub(), t.vsact(), t.rscr());
    }

    public static String indexRemittanceDedupedKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_rd_inv_activity ON " + t.rd() + " (invoice_norm, activity_id)";
    }

    /**
     * Per-(invoice, activity) first/last denial codes sourced from {@code claim_activities} (fallback
     * {@code claims.denial_code}). Includes every remittance row for this office — no payment-reference
     * dedup or valid-receiver filter — so activity-level denials are preserved when the claim header
     * denial is null.
     */
    public static String createRemittanceActivityDenials(ActivityReportTempTableNames t) {
        String parsedRh = parseDateTime("rh.transaction_date");
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    invoice_norm,
                    activity_id,
                    MAX(CASE WHEN denial_first_rn = 1 THEN denial_code END) AS InitialDenialCode,
                    MAX(CASE WHEN denial_last_rn = 1 THEN denial_code END) AS LastDenialCode
                FROM (
                    SELECT
                        src.*,
                        ROW_NUMBER() OVER (
                            PARTITION BY src.invoice_norm, src.activity_id
                            ORDER BY src.parsed_remit_date ASC, src.claim_pk ASC
                        ) AS denial_first_rn,
                        ROW_NUMBER() OVER (
                            PARTITION BY src.invoice_norm, src.activity_id
                            ORDER BY src.parsed_remit_date DESC, src.claim_pk DESC
                        ) AS denial_last_rn
                    FROM (
                        SELECT
                            c.id AS claim_pk,
                            LOWER(TRIM(c.claim_id)) AS invoice_norm,
                            ca.activity_id AS activity_id,
                            %s AS parsed_remit_date,
                            COALESCE(NULLIF(TRIM(ca.denial_code), ''), NULLIF(TRIM(c.denial_code), '')) AS denial_code
                        FROM crs.claims c
                        JOIN crs.remittance_header rh
                            ON rh.id = c.remittance_header_id
                        JOIN crs.claim_activities ca
                            ON ca.claim_id = c.id
                        WHERE rh.office_id = ?
                          AND c.claim_id IS NOT NULL
                          AND TRIM(c.claim_id) <> ''
                    ) src
                ) numbered
                GROUP BY invoice_norm, activity_id
                """
                .formatted(t.rad(), parsedRh);
    }

    public static String indexRemittanceActivityDenialsKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_rad_norm_activity ON " + t.rad() + " (invoice_norm, activity_id)";
    }

    /**
     * One row per submission claim when any remittance exists for the invoice in that submission's window.
     * Used to treat activities missing from a partial remittance as rejected (not unprocessed).
     */
    public static String createSubmissionHasRemittance(ActivityReportTempTableNames t) {
        String pRemit = parseDateTime("rh.transaction_date");
        String pSub = parseDateTime("sc.SubmissionTransactionDate");
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    sc.tableid AS sub_claim_pk,
                    1 AS SubmissionHasRemittance
                FROM %s sc
                LEFT JOIN %s vsub
                    ON vsub.invoice_norm = sc.claim_invoice_norm
                WHERE EXISTS (
                    SELECT 1
                    FROM crs.claims c
                    JOIN crs.remittance_header rh
                        ON rh.id = c.remittance_header_id
                    WHERE LOWER(TRIM(c.claim_id)) = sc.claim_invoice_norm
                      AND %s >= %s
                      AND (
                          sc.next_submission_date IS NULL
                          OR %s < sc.next_submission_date
                      )
                      AND (
                          vsub.invoice_norm IS NULL
                          OR TRIM(rh.sender_id) = TRIM(vsub.valid_receiver_id)
                      )
                )
                """
                .formatted(t.shr(), t.sr(), t.vsub(), pRemit, pSub, pRemit);
    }

    public static String indexSubmissionHasRemittancePk(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_shr_sub ON " + t.shr() + " (sub_claim_pk)";
    }

    /**
     * Activities that appear on more than one submission for the same invoice in this office.
     * Used to keep submission-window remittance mapping for resubmitted lines while allowing
     * later orphan remittances (e.g. clawbacks) for activities that only exist on the original submission.
     */
    public static String createMultiSubActivities(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    sc.OfficeID AS OfficeID,
                    sc.claim_invoice_norm AS claim_invoice_norm,
                    sa.ActivityID AS ActivityID
                FROM %s sc
                JOIN crs.submissionactivity sa ON sa.ClaimID = sc.tableid
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM %s fsup
                    WHERE fsup.superseded_pk = sc.tableid
                )
                GROUP BY sc.OfficeID, sc.claim_invoice_norm, sa.ActivityID
                HAVING COUNT(DISTINCT sc.tableid) > 1
                """
                .formatted(t.msa(), t.sr(), t.fsup());
    }

    public static String indexMultiSubActivitiesKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_msa_keys ON " + t.msa() + " (OfficeID, claim_invoice_norm, ActivityID)";
    }

    /** Activities present on a correction submission for each invoice in this office. */
    public static String createCorrectionActivities(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT DISTINCT
                    sc.OfficeID AS OfficeID,
                    sc.claim_invoice_norm AS invoice_norm,
                    sa.ActivityID AS ActivityID
                FROM %s sc
                JOIN crs.submissionactivity sa
                    ON sa.ClaimID = sc.tableid
                WHERE LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                """
                .formatted(t.cact(), t.sr());
    }

    public static String indexCorrectionActivitiesKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_cact_keys ON " + t.cact() + " (OfficeID, invoice_norm, ActivityID)";
    }

    /** Invoices that have at least one correction submission in this office. */
    public static String createCorrectionInvoices(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT DISTINCT
                    sc.OfficeID AS OfficeID,
                    sc.claim_invoice_norm AS invoice_norm
                FROM %s sc
                WHERE LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                """
                .formatted(t.cinvc(), t.sr());
    }

    public static String indexCorrectionInvoicesNorm(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_cinvc_norm ON " + t.cinvc() + " (OfficeID, invoice_norm)";
    }

    /** Activities present on a reconciliation submission for each invoice in this office. */
    public static String createReconciliationActivities(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT DISTINCT
                    sc.OfficeID AS OfficeID,
                    sc.claim_invoice_norm AS invoice_norm,
                    sa.ActivityID AS ActivityID
                FROM %s sc
                JOIN crs.submissionactivity sa
                    ON sa.ClaimID = sc.tableid
                WHERE LOWER(COALESCE(sc.ResubmissionType, '')) = 'reconciliation'
                """
                .formatted(t.react(), t.sr());
    }

    public static String indexReconciliationActivitiesKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_react_keys ON " + t.react() + " (OfficeID, invoice_norm, ActivityID)";
    }

    /** Invoices that have at least one reconciliation submission in this office. */
    public static String createReconciliationInvoices(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT DISTINCT
                    sc.OfficeID AS OfficeID,
                    sc.claim_invoice_norm AS invoice_norm
                FROM %s sc
                WHERE LOWER(COALESCE(sc.ResubmissionType, '')) = 'reconciliation'
                """
                .formatted(t.rinvc(), t.sr());
    }

    public static String indexReconciliationInvoicesNorm(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_rinvc_norm ON " + t.rinvc() + " (OfficeID, invoice_norm)";
    }

    public static String createSubRanked(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    sc.*,
                    sh.TransactionDate AS SubmissionTransactionDate,
                    sh.SenderID,
                    sh.ReceiverID,
                    sh.office_id AS OfficeID,
                    srt.ResubmissionType AS ResubmissionType,
                    LEAD(%s) OVER (
                        PARTITION BY sc.claim_invoice_norm
                        ORDER BY %s
                    ) AS next_submission_date,
                    COUNT(*) OVER (
                        PARTITION BY sc.claim_invoice_norm
                    ) - 1 AS ResubmissionCount,
                    MAX(%s) OVER (
                        PARTITION BY sc.claim_invoice_norm
                    ) AS LastResubmissionDate,
                    MIN(%s) OVER (
                        PARTITION BY sc.claim_invoice_norm
                    ) AS InvoiceFirstSubDate
                FROM crs.submissionclaim sc
                JOIN crs.submissionheader sh
                    ON sc.HeaderID = sh.tableid
                LEFT JOIN (
                    SELECT ClaimID, MAX(`Type`) AS ResubmissionType
                    FROM crs.submissionResubmission
                    GROUP BY ClaimID
                ) srt
                    ON srt.ClaimID = sc.tableid
                WHERE sc.ClaimInvoiceID IS NOT NULL
                  AND TRIM(sc.ClaimInvoiceID) <> ''
                  AND sh.office_id = ?
                """
                .formatted(
                        t.sr(),
                        parseDateTime("sh.TransactionDate"),
                        parseDateTime("sh.TransactionDate"),
                        parseDateTime("sh.TransactionDate"),
                        parseDateTime("sh.TransactionDate"));
    }

    /**
     * Backfills NULL/blank {@code SubmissionTransactionDate} in the sub-ranked temp table from the invoice's
     * other (dated) submissions: resubmissions take the invoice's latest known submission date
     * ({@code LastResubmissionDate}), first submissions take the earliest known one
     * ({@code InvoiceFirstSubDate}). Invoices with no dated submission at all stay NULL and still go through
     * the NULL_OR_BLANK_SUBMISSION_DATE insert pass.
     */
    public static String backfillNullSubmissionDates(ActivityReportTempTableNames t) {
        return """
                UPDATE %s
                SET SubmissionTransactionDate = DATE_FORMAT(
                    CASE
                        WHEN LOWER(COALESCE(ResubmissionType, '')) <> '' THEN LastResubmissionDate
                        ELSE InvoiceFirstSubDate
                    END,
                    '%%d/%%m/%%Y %%H:%%i')
                WHERE (SubmissionTransactionDate IS NULL OR TRIM(SubmissionTransactionDate) = '')
                  AND InvoiceFirstSubDate IS NOT NULL
                """
                .formatted(t.sr());
    }

    public static String createDiagnosisAgg(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    sd.ClaimID,
                    GROUP_CONCAT(
                        CASE
                            WHEN sd.Type = 'Principal' THEN CONCAT('Principal : ', sd.Code)
                            ELSE sd.Code
                        END
                        ORDER BY
                            CASE WHEN sd.Type = 'Principal' THEN 1 ELSE 2 END,
                            sd.Code
                        SEPARATOR ', '
                    ) AS Diagnosis,
                    MAX(CASE WHEN sd.Type = 'Principal' THEN sd.Code END) AS PrimaryDiagnosis
                FROM crs.submissiondiagnosis sd
                JOIN %s sc
                    ON sd.ClaimID = sc.tableid
                GROUP BY sd.ClaimID
                """
                .formatted(t.da(), t.sr());
    }

    public static String createRemittanceMapped(ActivityReportTempTableNames t) {
        String pRemitDr = parseDateTime("dr.RemittanceTransactionDate");
        String pRemitMapped = parseDateTime("mapped.RemittanceTransactionDate");
        String pSub = parseDateTime("sc.SubmissionTransactionDate");
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    mapped.sub_claim_pk,
                    mapped.claim_id,
                    mapped.activity_id,
                    mapped.IDPayer,
                    mapped.payment_reference,
                    mapped.comments,
                    mapped.settlement_date,
                    mapped.RemittanceTransactionDate,
                    mapped.transaction_id,
                    mapped.payment_amount,
                    mapped.net_amount,
                    mapped.denial_code,
                    mapped.prior_authorization_id,
                    mapped.in_submission_window,
                    mapped.keep_for_payment,
                    ROW_NUMBER() OVER (
                        PARTITION BY mapped.sub_claim_pk, mapped.activity_id
                        ORDER BY %s
                    ) AS denial_first_rn,
                    ROW_NUMBER() OVER (
                        PARTITION BY mapped.sub_claim_pk, mapped.activity_id
                        ORDER BY %s DESC
                    ) AS denial_last_rn,
                    ROW_NUMBER() OVER (
                        PARTITION BY mapped.sub_claim_pk, mapped.activity_id
                        ORDER BY mapped.keep_for_payment DESC, %s
                    ) AS first_rn,
                    ROW_NUMBER() OVER (
                        PARTITION BY mapped.sub_claim_pk, mapped.activity_id
                        ORDER BY mapped.keep_for_payment DESC, %s DESC
                    ) AS last_rn
                FROM (
                    SELECT
                        sc.tableid AS sub_claim_pk,
                        dr.claim_id AS claim_id,
                        dr.activity_id AS activity_id,
                        dr.IDPayer AS IDPayer,
                        dr.payment_reference AS payment_reference,
                        dr.comments AS comments,
                        dr.settlement_date AS settlement_date,
                        dr.RemittanceTransactionDate AS RemittanceTransactionDate,
                        dr.transaction_id AS transaction_id,
                        dr.payment_amount AS payment_amount,
                        dr.net_amount AS net_amount,
                        dr.denial_code AS denial_code,
                        dr.prior_authorization_id AS prior_authorization_id,
                        dr.keep_for_payment AS keep_for_payment,
                        CASE
                            WHEN sc.next_submission_date IS NULL
                              OR %s < sc.next_submission_date
                                THEN 1
                            ELSE 0
                        END AS in_submission_window
                    FROM %s sc
                    JOIN %s dr
                        ON dr.invoice_norm = sc.claim_invoice_norm
                       AND %s >= %s
                    WHERE (
                            sc.next_submission_date IS NULL
                            OR %s < sc.next_submission_date
                            OR NOT EXISTS (
                                SELECT 1
                                FROM %s msa
                                WHERE msa.OfficeID = sc.OfficeID
                                  AND msa.claim_invoice_norm = sc.claim_invoice_norm
                                  AND msa.ActivityID = dr.activity_id
                            )
                       )
                       AND NOT EXISTS (
                           SELECT 1
                           FROM %s fsup
                           WHERE fsup.superseded_pk = sc.tableid
                       )
                ) mapped
                """
                .formatted(
                        t.rm(),
                        pRemitMapped,
                        pRemitMapped,
                        pRemitMapped,
                        pRemitMapped,
                        pRemitDr,
                        t.sr(),
                        t.rd(),
                        pRemitDr,
                        pSub,
                        pRemitDr,
                        t.msa(),
                        t.fsup());
    }

    public static String createRemittanceSummary(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    agg.sub_claim_pk,
                    agg.claim_id,
                    agg.activity_id,
                    agg.IDPayer,
                    agg.FirstRemittanceDate,
                    agg.LastRemittanceDate,
                    agg.RemittanceTransactionDate,
                    agg.SettlementDate,
                    agg.PaymentReference,
                    agg.RemittanceComment,
                    CASE
                        WHEN rad.invoice_norm IS NOT NULL THEN rad.InitialDenialCode
                        ELSE agg.InitialDenialCode
                    END AS InitialDenialCode,
                    CASE
                        WHEN rad.invoice_norm IS NOT NULL THEN rad.LastDenialCode
                        ELSE agg.LastDenialCode
                    END AS LastDenialCode,
                    agg.InitialRejectedAmt,
                    agg.RejectedAmt,
                    agg.RemittedAmt,
                    agg.InitialWindowRemittedAmt,
                    agg.LastRemittedAmt,
                    agg.LastRemittanceTransactionId,
                    agg.RemPriorAuthorizationID
                FROM (
                    SELECT
                        sub_claim_pk,
                        claim_id,
                        activity_id,
                        MAX(CASE WHEN first_rn = 1 THEN IDPayer END) AS IDPayer,
                        MIN(CASE WHEN keep_for_payment = 1 THEN %s END) AS FirstRemittanceDate,
                        MAX(CASE WHEN keep_for_payment = 1 THEN %s END) AS LastRemittanceDate,
                        MAX(CASE WHEN last_rn = 1 THEN RemittanceTransactionDate END) AS RemittanceTransactionDate,
                        MAX(CASE WHEN first_rn = 1 THEN settlement_date END) AS SettlementDate,
                        MAX(CASE WHEN first_rn = 1 THEN payment_reference END) AS PaymentReference,
                        MAX(CASE WHEN first_rn = 1 THEN comments END) AS RemittanceComment,
                        MAX(CASE WHEN denial_first_rn = 1 THEN NULLIF(TRIM(denial_code), '') END) AS InitialDenialCode,
                        MAX(CASE WHEN denial_last_rn = 1 THEN NULLIF(TRIM(denial_code), '') END) AS LastDenialCode,
                        MAX(CASE WHEN first_rn = 1 THEN net_amount - COALESCE(payment_amount, 0) END) AS InitialRejectedAmt,
                        MAX(CASE WHEN last_rn = 1 THEN net_amount - COALESCE(payment_amount, 0) END) AS RejectedAmt,
                        COALESCE(SUM(CASE WHEN keep_for_payment = 1 THEN payment_amount ELSE 0 END), 0) AS RemittedAmt,
                        COALESCE(SUM(CASE WHEN keep_for_payment = 1 AND in_submission_window = 1 THEN payment_amount ELSE 0 END), 0)
                            AS InitialWindowRemittedAmt,
                        MAX(CASE WHEN last_rn = 1 THEN COALESCE(payment_amount, 0) END) AS LastRemittedAmt,
                        MAX(CASE WHEN last_rn = 1 THEN transaction_id END) AS LastRemittanceTransactionId,
                        MAX(CASE WHEN last_rn = 1 THEN prior_authorization_id END) AS RemPriorAuthorizationID
                    FROM %s
                    GROUP BY sub_claim_pk, claim_id, activity_id
                ) agg
                LEFT JOIN %s rad
                    ON rad.invoice_norm = LOWER(TRIM(agg.claim_id))
                   AND rad.activity_id = agg.activity_id
                """
                .formatted(
                        t.rs(),
                        parseDateTime("RemittanceTransactionDate"),
                        parseDateTime("RemittanceTransactionDate"),
                        t.rm(),
                        t.rad());
    }

    /**
     * Per-invoice "first remittance" in this office. One row per {@code claim_id_norm} that has any
     * remittance for this office; that row points at the {@code crs.claims} PK of the earliest remittance
     * (by parsed {@code rh.transaction_date}), and exposes the header/claim-level fields we need when
     * the claim's source becomes the remittance side (because the original submission is missing in DB).
     */
    public static String createInvoiceRemitFirst(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    r.claim_id_norm                       AS invoice_norm,
                    r.claim_pk                            AS first_claim_pk,
                    r.remittance_header_id                AS first_remit_header_id,
                    r.transaction_date_raw                AS FirstRemittanceRaw,
                    r.parsed_remit_date                   AS FirstRemittanceDate,
                    r.transaction_id                      AS RemittanceTransactionId,
                    r.sender_id                           AS HeaderSenderId,
                    r.receiver_id                         AS HeaderReceiverId,
                    r.payer_id                            AS IDPayer,
                    r.payment_reference                   AS PaymentReference,
                    r.settlement_date                     AS SettlementDate,
                    r.comments                            AS RemittanceComment,
                    r.claim_denial_code                   AS ClaimDenialCode,
                    r.facility_id                         AS ClaimFacilityId,
                    r.provider_id                         AS ClaimProviderId
                FROM (
                    SELECT
                        c.id                              AS claim_pk,
                        LOWER(TRIM(c.claim_id))           AS claim_id_norm,
                        c.remittance_header_id            AS remittance_header_id,
                        rh.transaction_date               AS transaction_date_raw,
                        %s                                AS parsed_remit_date,
                        rh.transaction_id                 AS transaction_id,
                        rh.sender_id                      AS sender_id,
                        rh.receiver_id                    AS receiver_id,
                        c.payer_id                        AS payer_id,
                        c.payment_reference               AS payment_reference,
                        c.settlement_date                 AS settlement_date,
                        c.comments                        AS comments,
                        c.denial_code                     AS claim_denial_code,
                        c.facility_id                     AS facility_id,
                        c.provider_id                     AS provider_id,
                        ROW_NUMBER() OVER (
                            PARTITION BY LOWER(TRIM(c.claim_id))
                            ORDER BY %s ASC, c.id ASC
                        ) AS rn
                    FROM crs.claims c
                    JOIN crs.remittance_header rh
                        ON rh.id = c.remittance_header_id
                    LEFT JOIN %s vsub
                        ON vsub.invoice_norm = LOWER(TRIM(c.claim_id))
                    WHERE rh.office_id = ?
                      AND c.claim_id IS NOT NULL
                      AND TRIM(c.claim_id) <> ''
                      AND (
                          vsub.invoice_norm IS NULL
                          OR TRIM(rh.sender_id) = TRIM(vsub.valid_receiver_id)
                      )
                ) r
                WHERE r.rn = 1
                """
                .formatted(
                        t.irf(),
                        parseDateTime("rh.transaction_date"),
                        parseDateTime("rh.transaction_date"),
                        t.vsub());
    }

    public static String indexInvoiceRemitFirstNorm(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_irf_norm ON " + t.irf() + " (invoice_norm)";
    }

    /**
     * Per-(claim_id_norm, activity_id) remittance aggregate for this office. Used by the
     * remittance-sourced INSERT path so it can compute RemittedAmt / LastRemittedAmount / first+last
     * denial codes / etc. without depending on submissionclaim (which may be missing for the original).
     */
    public static String createRemitActivitySummary(ActivityReportTempTableNames t) {
        String parsedRh = parseDateTime("rh.transaction_date");
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    agg.invoice_norm,
                    agg.activity_id,
                    agg.FirstRemittanceDate,
                    agg.LastRemittanceDate,
                    agg.RemittanceTransactionDateRaw,
                    agg.InitialRemittanceNetAmt,
                    CASE
                        WHEN rad.invoice_norm IS NOT NULL THEN rad.InitialDenialCode
                        ELSE agg.InitialDenialCode
                    END AS InitialDenialCode,
                    CASE
                        WHEN rad.invoice_norm IS NOT NULL THEN rad.LastDenialCode
                        ELSE agg.LastDenialCode
                    END AS LastDenialCode,
                    agg.InitialRejectedAmt,
                    agg.RemittedAmt,
                    agg.LastRemittedAmt,
                    agg.LastRemittanceTransactionId,
                    agg.LastPriorAuthorizationId,
                    agg.RemittanceCount
                FROM (
                    SELECT
                        invoice_norm,
                        activity_id,
                        MIN(CASE WHEN keep_for_payment = 1 THEN parsed_remit_date END) AS FirstRemittanceDate,
                        MAX(CASE WHEN keep_for_payment = 1 THEN parsed_remit_date END) AS LastRemittanceDate,
                        MAX(CASE WHEN last_rn = 1 THEN transaction_date_raw END) AS RemittanceTransactionDateRaw,
                        MAX(CASE WHEN first_rn = 1 THEN net_amount END) AS InitialRemittanceNetAmt,
                        MAX(CASE WHEN denial_first_rn = 1 THEN denial_code END) AS InitialDenialCode,
                        MAX(CASE WHEN denial_last_rn = 1 THEN denial_code END) AS LastDenialCode,
                        MAX(CASE WHEN first_rn = 1 THEN net_amount - COALESCE(payment_amount, 0) END) AS InitialRejectedAmt,
                        COALESCE(SUM(CASE WHEN keep_for_payment = 1 THEN payment_amount ELSE 0 END), 0) AS RemittedAmt,
                        MAX(CASE WHEN last_rn = 1 THEN COALESCE(payment_amount, 0) END) AS LastRemittedAmt,
                        MAX(CASE WHEN last_rn = 1 THEN transaction_id END) AS LastRemittanceTransactionId,
                        MAX(CASE WHEN last_rn = 1 THEN prior_authorization_id END) AS LastPriorAuthorizationId,
                        COUNT(DISTINCT CASE WHEN keep_for_payment = 1 THEN claim_pk END) AS RemittanceCount
                    FROM (
                        SELECT
                            all_rows.*,
                            ROW_NUMBER() OVER (
                                PARTITION BY all_rows.invoice_norm, all_rows.activity_id
                                ORDER BY all_rows.parsed_remit_date ASC, all_rows.claim_pk ASC
                            ) AS denial_first_rn,
                            ROW_NUMBER() OVER (
                                PARTITION BY all_rows.invoice_norm, all_rows.activity_id
                                ORDER BY all_rows.parsed_remit_date DESC, all_rows.claim_pk DESC
                            ) AS denial_last_rn,
                            ROW_NUMBER() OVER (
                                PARTITION BY all_rows.invoice_norm, all_rows.activity_id
                                ORDER BY all_rows.keep_for_payment DESC,
                                         all_rows.parsed_remit_date ASC,
                                         all_rows.claim_pk ASC
                            ) AS first_rn,
                            ROW_NUMBER() OVER (
                                PARTITION BY all_rows.invoice_norm, all_rows.activity_id
                                ORDER BY all_rows.keep_for_payment DESC,
                                         all_rows.parsed_remit_date DESC,
                                         all_rows.claim_pk DESC
                            ) AS last_rn
                        FROM (
                            SELECT
                                deduped.claim_pk,
                                deduped.invoice_norm,
                                deduped.activity_id,
                                deduped.payment_reference,
                                deduped.transaction_date_raw,
                                deduped.parsed_remit_date,
                                deduped.transaction_id,
                                deduped.net_amount,
                                deduped.payment_amount,
                                deduped.denial_code,
                                deduped.prior_authorization_id,
                                CASE
                                    WHEN deduped.payment_reference IS NULL
                                      OR TRIM(deduped.payment_reference) = ''
                                      OR deduped.dup_rn = 1
                                        THEN 1
                                    ELSE 0
                                END AS keep_for_payment
                            FROM (
                                SELECT
                                c.id                              AS claim_pk,
                                LOWER(TRIM(c.claim_id))           AS invoice_norm,
                                ca.activity_id                    AS activity_id,
                                c.payment_reference               AS payment_reference,
                                rh.transaction_date               AS transaction_date_raw,
                                %s                                AS parsed_remit_date,
                                rh.transaction_id                 AS transaction_id,
                                ca.net_amount                     AS net_amount,
                                ca.payment_amount                 AS payment_amount,
                                COALESCE(NULLIF(TRIM(ca.denial_code), ''), NULLIF(TRIM(c.denial_code), '')) AS denial_code,
                                ca.prior_authorization_id         AS prior_authorization_id,
                                ROW_NUMBER() OVER (
                                    PARTITION BY LOWER(TRIM(c.claim_id)), ca.activity_id, TRIM(c.payment_reference),
                                                 COALESCE(ca.payment_amount, 0)
                                    ORDER BY COALESCE(rscr.valid_act_count, 0) DESC,
                                             %s ASC, c.id ASC
                                ) AS dup_rn
                            FROM crs.claims c
                            JOIN crs.remittance_header rh
                                ON rh.id = c.remittance_header_id
                            JOIN crs.claim_activities ca
                                ON ca.claim_id = c.id
                            LEFT JOIN %s vsub
                                ON vsub.invoice_norm = LOWER(TRIM(c.claim_id))
                            LEFT JOIN %s vsact
                                ON vsact.invoice_norm = LOWER(TRIM(c.claim_id))
                               AND vsact.ActivityID = ca.activity_id
                            LEFT JOIN %s rscr
                                ON rscr.claim_pk = c.id
                            WHERE rh.office_id = ?
                              AND c.claim_id IS NOT NULL
                              AND TRIM(c.claim_id) <> ''
                              AND (vsub.invoice_norm IS NULL
                                   OR (vsact.ActivityID IS NOT NULL
                                       AND TRIM(rh.sender_id) = TRIM(vsub.valid_receiver_id)))
                            ) deduped
                        ) all_rows
                    ) src
                    GROUP BY invoice_norm, activity_id
                ) agg
                LEFT JOIN %s rad
                    ON rad.invoice_norm = agg.invoice_norm
                   AND rad.activity_id = agg.activity_id
                """
                .formatted(t.rsa(), parsedRh, parsedRh, t.vsub(), t.vsact(), t.rscr(), t.rad());
    }

    public static String indexRemitActivitySummaryKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_rsa_norm_activity ON " + t.rsa() + " (invoice_norm, activity_id)";
    }

    public static String createRemittanceCount(ActivityReportTempTableNames t) {
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    LOWER(TRIM(c.claim_id)) AS claim_id_norm,
                    COUNT(DISTINCT c.id) AS RemittanceCount
                FROM crs.claims c
                INNER JOIN %s ts ON LOWER(TRIM(c.claim_id)) = ts.claim_invoice_norm
                WHERE c.claim_id IS NOT NULL
                  AND TRIM(c.claim_id) <> ''
                GROUP BY LOWER(TRIM(c.claim_id))
                """
                .formatted(t.rc(), t.sr());
    }

    /**
     * Per-office chain summary keyed by (sub_claim_pk, ActivityID) with denormalized chain-level aggregates.
     *
     * <p>A "chain" groups an original submission activity with any subsequent correction/reconciliation
     * resubmissions for the same claim. The chain key is resolved per (Office, Invoice) only when the invoice
     * has a correction/reconciliation resubmission:
     * <ul>
     *   <li>if the {@code LEFT(ActivityID, len-1)} prefix spans 2+ submissions, chain by prefix
     *       ({@code 'P:'+prefix}) — handles corrections that keep the ID prefix (e.g. ...1 -> ...2),
     *       even when the CPT code changed;</li>
     *   <li>else if the activity's CPT {@code Code} appears in 2+ submissions of the invoice, chain by code
     *       ({@code 'C:'+Code}) — handles corrections that fully regenerate ActivityIDs but keep the code;</li>
     *   <li>otherwise the full ActivityID (its own chain).</li>
     * </ul>
     * Prefix is tried first so clean ...1/...2 correction pairs are never collapsed by an unrelated activity
     * that happens to share the same CPT code.
     * Non-correction invoices always key on the full ActivityID, so distinct services are never merged.
     *
     * <p>Per (Office, Invoice, chain) it computes:
     * <ul>
     *   <li>{@code ChainInitialNetAmt}: net of the activity from the earliest submission in the chain.</li>
     *   <li>{@code ChainRemittedAmt}: sum of {@code payment_amount} across all remittances of all activities
     *       in the chain (multiple remits per activity are summed; resubmission remits are also added).</li>
     *   <li>{@code ChainPostInitialRemittedAmt}: same sum excluding the earliest submission. This is used
     *       when a correction changes the CPT code, because that rule ignores the original activity's
     *       remittance but must still include later reconciliation remittances.</li>
     *   <li>{@code ChainInitialRejectedAmt}: {@code (net - payment)} from the first remittance (by date) in
     *       the chain.</li>
     *   <li>{@code ChainLastRemittedAmount}: payment of the latest remittance in the chain.</li>
     *   <li>{@code ChainInitialDenialCode} / {@code ChainLastDenialCode}: denial codes from the
     *       earliest / latest remittance in the chain (so correction activity IDs still inherit
     *       denials remitted against the original activity ID).</li>
     *   <li>{@code ChainHasAnyRemittance}: 1 if any activity in the chain has at least one remittance.</li>
     * </ul>
     *
     * Built once per office (sees all submissions/remits regardless of the chunked INSERT below, so chain
     * aggregates remain correct even when a chain spans submission months).
     */
    public static String createChainSummary(ActivityReportTempTableNames t) {
        String parsedSubDate = parseDateTime("sc.SubmissionTransactionDate");
        return """
                CREATE TEMPORARY TABLE %s AS
                SELECT
                    ranked.sub_claim_pk,
                    ranked.ActivityID,
                    ranked.OfficeID,
                    ranked.InvoiceNo,
                    ranked.chain_key,
                    MAX(CASE WHEN ranked.rn_first_sub = 1 THEN ranked.activity_net END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainInitialNetAmt,
                    MAX(CASE WHEN ranked.rn_first_sub = 1 THEN ranked.activity_code END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainInitialActivityCode,
                    MAX(CASE WHEN ranked.rn_first_sub = 1 THEN ranked.ActivityID END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainInitialActivityID,
                    MAX(CASE WHEN ranked.rn_first_sub = 1 THEN COALESCE(ranked.InitialWindowRemittedAmt, 0) END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainInitialSubmissionRemittedAmt,
                    MAX(CASE WHEN ranked.rn_first_sub = 1 AND ranked.FirstRemittanceDate IS NOT NULL THEN 1 ELSE 0 END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainInitialSubmissionHasRemit,
                    COALESCE(SUM(ranked.RemittedAmt) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ), 0) AS ChainRemittedAmt,
                    COALESCE(SUM(CASE
                        WHEN ranked.rn_first_sub <> 1 THEN ranked.RemittedAmt
                        ELSE 0
                    END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ), 0) AS ChainPostInitialRemittedAmt,
                    MAX(CASE
                            WHEN ranked.rn_first_remit = 1 AND ranked.FirstRemittanceDate IS NOT NULL
                                THEN COALESCE(ranked.InitialRejectedAmt, 0)
                        END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainInitialRejectedAmt,
                    MAX(CASE
                            WHEN ranked.rn_last_remit = 1 AND ranked.LastRemittanceDate IS NOT NULL
                                THEN COALESCE(ranked.LastRemittedAmt, 0)
                        END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainLastRemittedAmount,
                    MAX(CASE
                            WHEN ranked.rn_first_remit = 1 AND ranked.FirstRemittanceDate IS NOT NULL
                                THEN ranked.InitialDenialCode
                        END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainInitialDenialCode,
                    MAX(CASE
                            WHEN ranked.rn_last_remit = 1 AND ranked.LastRemittanceDate IS NOT NULL
                                THEN ranked.LastDenialCode
                        END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainLastDenialCode,
                    MAX(CASE WHEN ranked.FirstRemittanceDate IS NOT NULL THEN 1 ELSE 0 END) OVER (
                        PARTITION BY ranked.OfficeID, ranked.InvoiceNo, ranked.chain_key
                    ) AS ChainHasAnyRemittance
                FROM (
                    SELECT
                        keyed.*,
                        ROW_NUMBER() OVER (
                            PARTITION BY keyed.OfficeID, keyed.InvoiceNo, keyed.chain_key
                            ORDER BY keyed.parsed_sub_date ASC, keyed.sub_claim_pk ASC
                        ) AS rn_first_sub,
                        ROW_NUMBER() OVER (
                            PARTITION BY keyed.OfficeID, keyed.InvoiceNo, keyed.chain_key
                            ORDER BY (keyed.FirstRemittanceDate IS NULL) ASC,
                                     keyed.FirstRemittanceDate ASC,
                                     keyed.sub_claim_pk ASC
                        ) AS rn_first_remit,
                        ROW_NUMBER() OVER (
                            PARTITION BY keyed.OfficeID, keyed.InvoiceNo, keyed.chain_key
                            ORDER BY (keyed.LastRemittanceDate IS NULL) ASC,
                                     keyed.LastRemittanceDate DESC,
                                     keyed.sub_claim_pk DESC
                        ) AS rn_last_remit
                    FROM (
                        SELECT
                            base.*,
                            CASE
                                WHEN base.invoice_has_correction = 0 THEN base.ActivityID
                                WHEN base.prefix_sub_count > 1 THEN CONCAT('P:', base.activity_base)
                                WHEN base.code_sub_count > 1 THEN CONCAT('C:', COALESCE(base.activity_code, ''))
                                ELSE base.ActivityID
                            END AS chain_key
                        FROM (
                            SELECT
                                flagged.*,
                                SUM(CASE WHEN flagged.rn_sub_in_codegroup = 1 THEN 1 ELSE 0 END) OVER (
                                    PARTITION BY flagged.OfficeID, flagged.InvoiceNo, flagged.activity_code
                                ) AS code_sub_count,
                                SUM(CASE WHEN flagged.rn_sub_in_pfxgroup = 1 THEN 1 ELSE 0 END) OVER (
                                    PARTITION BY flagged.OfficeID, flagged.InvoiceNo, flagged.activity_base
                                ) AS prefix_sub_count
                            FROM (
                                SELECT
                                    sc.OfficeID                       AS OfficeID,
                                    sc.ClaimInvoiceID                 AS InvoiceNo,
                                    sc.tableid                        AS sub_claim_pk,
                                    sa.ActivityID                     AS ActivityID,
                                    LEFT(sa.ActivityID, GREATEST(CHAR_LENGTH(sa.ActivityID) - 1, 0)) AS activity_base,
                                    sa.Net                            AS activity_net,
                                    sa.Code                           AS activity_code,
                                    %s                                AS parsed_sub_date,
                                    rs.FirstRemittanceDate            AS FirstRemittanceDate,
                                    rs.LastRemittanceDate             AS LastRemittanceDate,
                                    COALESCE(rs.RemittedAmt, 0)       AS RemittedAmt,
                                    COALESCE(rs.InitialWindowRemittedAmt, 0) AS InitialWindowRemittedAmt,
                                    rs.InitialRejectedAmt             AS InitialRejectedAmt,
                                    rs.LastRemittedAmt                AS LastRemittedAmt,
                                    rs.InitialDenialCode              AS InitialDenialCode,
                                    rs.LastDenialCode                 AS LastDenialCode,
                                    SUM(CASE
                                            WHEN LOWER(COALESCE(sc.ResubmissionType, '')) IN ('correction','reconciliation')
                                                THEN 1
                                            ELSE 0
                                        END) OVER (
                                            PARTITION BY sc.OfficeID, sc.ClaimInvoiceID
                                        ) AS invoice_has_correction,
                                    ROW_NUMBER() OVER (
                                        PARTITION BY sc.OfficeID, sc.ClaimInvoiceID, sa.Code, sc.tableid
                                        ORDER BY sc.tableid
                                    ) AS rn_sub_in_codegroup,
                                    ROW_NUMBER() OVER (
                                        PARTITION BY sc.OfficeID, sc.ClaimInvoiceID,
                                                     LEFT(sa.ActivityID, GREATEST(CHAR_LENGTH(sa.ActivityID) - 1, 0)),
                                                     sc.tableid
                                        ORDER BY sc.tableid
                                    ) AS rn_sub_in_pfxgroup
                                FROM %s sc
                                JOIN crs.submissionactivity sa ON sa.ClaimID = sc.tableid
                                LEFT JOIN %s rs ON rs.sub_claim_pk = sc.tableid AND rs.activity_id = sa.ActivityID
                                WHERE NOT EXISTS (
                                    SELECT 1
                                    FROM %s fsup
                                    WHERE fsup.superseded_pk = sc.tableid
                                )
                            ) flagged
                        ) base
                    ) keyed
                ) ranked
                """
                .formatted(t.cs(), parsedSubDate, t.sr(), t.rs(), t.fsup());
    }

    public static String indexChainSummaryJoin(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_cs_sub_activity ON " + t.cs() + " (sub_claim_pk, ActivityID)";
    }

    public static String indexSubRankedTableid(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_sr_tableid ON " + t.sr() + " (tableid)";
    }

    public static String indexSubRankedClaimNorm(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_sr_claim_norm ON " + t.sr() + " (claim_invoice_norm)";
    }

    public static String indexDiagnosisClaimId(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_da_claimid ON " + t.da() + " (ClaimID)";
    }

    public static String indexRemittanceSummaryKeys(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_rs_sub_activity ON " + t.rs() + " (sub_claim_pk, activity_id)";
    }

    public static String indexRemittanceCountNorm(ActivityReportTempTableNames t) {
        return "CREATE INDEX idx_ar_rc_claim_norm ON " + t.rc() + " (claim_id_norm)";
    }

    public static String countSubRanked(ActivityReportTempTableNames t) {
        return "SELECT COUNT(*) FROM " + t.sr();
    }

    public static String distinctSubmissionMonths(ActivityReportTempTableNames t) {
        return """
                SELECT DISTINCT
                    YEAR(%s) AS cy,
                    MONTH(%s) AS cm
                FROM %s
                WHERE SubmissionTransactionDate IS NOT NULL
                  AND TRIM(SubmissionTransactionDate) <> ''
                ORDER BY cy, cm
                """
                .formatted(
                        parseDateTime("SubmissionTransactionDate"),
                        parseDateTime("SubmissionTransactionDate"),
                        t.sr());
    }

    public static String countSubRankedForMonth(ActivityReportTempTableNames t) {
        String dt = parseDateTime("SubmissionTransactionDate");
        return "SELECT COUNT(*) FROM " + t.sr() + " WHERE YEAR(" + dt + ") = ? AND MONTH(" + dt + ") = ?";
    }

    public static String minMaxTableIdForMonth(ActivityReportTempTableNames t) {
        String dt = parseDateTime("SubmissionTransactionDate");
        return "SELECT MIN(tableid), MAX(tableid) FROM " + t.sr() + " WHERE YEAR(" + dt + ") = ? AND MONTH(" + dt + ") = ?";
    }

    public static String countSubRankedNullSubmissionDate(ActivityReportTempTableNames t) {
        return "SELECT COUNT(*) FROM " + t.sr() + """
                 WHERE SubmissionTransactionDate IS NULL
                    OR TRIM(SubmissionTransactionDate) = ''
                """;
    }

    /**
     * After per-month inserts, remove duplicate (invoice + chain) rows for this office.
     * Keeps the highest numeric {@code ClaimActivityNumber} in each (Office, Invoice, {@code ChainKey}) group —
     * that's the latest correction/reconciliation in the chain (e.g. ...662 wins over ...661, or the correction
     * submission wins over the original). Submission date and id are used only as fallback tiebreakers.
     */
    /**
     * Maps {@code activity_report.EncounterType} to {@code encounter_types} for one office after rows are inserted.
     */
    public static String populateEncounterTypeFieldsForOffice() {
        return """
                UPDATE crs.activity_report ar
                INNER JOIN crs.encounter_types et
                    ON et.encounter_type = TRIM(CAST(ar.EncounterType AS CHAR))
                SET
                    ar.encounter_type_description = et.encounter_type_description,
                    ar.patient_type = et.patient_type
                WHERE ar.OfficeID = ?
                """;
    }

    public static String deleteDuplicateInvoiceActivityRows() {
        return """
                DELETE FROM crs.activity_report
                WHERE id IN (
                    SELECT id FROM (
                        SELECT ar.id,
                            ROW_NUMBER() OVER (
                                PARTITION BY
                                    ar.OfficeID,
                                    ar.InvoiceNo,
                                    COALESCE(ar.ChainKey, ar.ClaimActivityNumber)
                                ORDER BY
                                    CASE
                                        WHEN ar.ClaimActivityNumber REGEXP '^[0-9]+$'
                                            THEN CAST(ar.ClaimActivityNumber AS UNSIGNED)
                                        ELSE 0
                                    END DESC,
                                    %s DESC,
                                    ar.id DESC
                            ) AS rn
                        FROM crs.activity_report ar
                        WHERE ar.OfficeID = ?
                    ) ranked
                    WHERE ranked.rn > 1
                )
                """
                .formatted(parseDateTime("ar.SubmissionTransactionDate"));
    }

    /**
     * Count of remittance-sourced invoices for this office (used by the writer to skip the new INSERT
     * altogether when there's nothing to do).
     */
    public static String countRemittanceSourcedInvoices(ActivityReportTempTableNames t) {
        return """
                SELECT COUNT(*)
                FROM %s irf
                LEFT JOIN (
                    SELECT claim_invoice_norm, InvoiceFirstSubDate
                    FROM %s
                    GROUP BY claim_invoice_norm, InvoiceFirstSubDate
                ) any_sub
                    ON any_sub.claim_invoice_norm = irf.invoice_norm
                WHERE irf.FirstRemittanceDate IS NOT NULL
                  AND (any_sub.InvoiceFirstSubDate IS NULL
                       OR irf.FirstRemittanceDate < any_sub.InvoiceFirstSubDate)
                """
                .formatted(t.irf(), t.sr());
    }

    /**
     * INSERT path for invoices whose first remittance pre-dates the first submission in our DB (or where
     * the submission is missing entirely). One row per {@code claim_activities} of the first remittance.
     *
     * <p>Binds: ({@code officeId}). NetAmt/InitialNetAmt come from {@code ca.net_amount}. Header fields
     * (Patient/Encounter/Member/EmiratesID/etc.) are borrowed from any available submission for the same
     * invoice (the earliest by parsed submission date, then by {@code tableid}); when none exists, those
     * fields fall back to {@code crs.claims}/{@code remittance_header} or {@code NULL}.
     */
    public static String insertActivityReportRemittanceSourced(ActivityReportTempTableNames t) {
        String parsedRemit = parseDateTime("irf.FirstRemittanceRaw");
        return """
                INSERT INTO crs.activity_report (
                    FacilityID,
                    Facility_Name,
                    InvoiceNo,
                    PatientID,
                    TransactionDate,
                    ActivityStartDate,
                    EncounterType,
                    encounter_type_description,
                    patient_type,
                    EncounterStartDate,
                    EncounterEndDate,
                    ClaimActivityNumber,
                    CPTCode,
                    CPTCategory,
                    CPTType,
                    Quantity,
                    OrderingClinician,
                    OrderingClinician_Name,
                    Clinician,
                    Clinician_Name,
                    ReceiverID,
                    Receiver_Name,
                    PayerID,
                    Payer_Name,
                    MemberID,
                    EmiratesIDNumber,
                    IDPayer,
                    PaymentReference,
                    PriorAuthorizationID,
                    GrossAmt,
                    PatientShare,
                    NetAmt,
                    InitialNetAmt,
                    Diagnosis,
                    PrimaryDiagnosis,
                    LastResubmissionDate,
                    FirstRemittanceDate,
                    LastRemittanceDate,
                    RemittedAmt,
                    LastRemittedAmount,
                    InitialRejectedAmt,
                    RejectedAmt,
                    UnprocessedAmt,
                    RejectionPercentage,
                    WriteOffAmt,
                    WriteOffStatus,
                    WriteOffComment,
                    LastDenialCode,
                    DenialComment,
                    DenialCategory,
                    DenialType,
                    LastCategory,
                    InitialDenialCode,
                    InitialDenialComment,
                    InitialDenialCategory,
                    InitialDenialType,
                    InitialCategory,
                    ResubmissionCount,
                    RemittanceCount,
                    RemittanceComment,
                    ResubmissionComment,
                    ClaimYear,
                    ClaimMonth,
                    AllSubmissionFiles,
                    SubmissionAllTransactionIds,
                    LastSubmissionFile,
                    LastSubmissionTransactionId,
                    LastRemittanceFile,
                    LastRemittanceTransactionId,
                    SettledAmt,
                    ReceiptStatus,
                    InitialDateSettlement,
                    OfficeID,
                    SubmissionTransactionDate,
                    RemittanceTransactionDate,
                    SettlementDate,
                    ClaimStatus,
                    PaymentStatus,
                    ResubmissionType,
                    ChainKey
                )
                SELECT
                    COALESCE(any_sub.FacilityID, irf.ClaimFacilityId) AS FacilityID,
                    off.office_name AS Facility_Name,
                    COALESCE(any_sub.ClaimInvoiceID, irf.invoice_norm) AS InvoiceNo,
                    any_sub.PatientID AS PatientID,
                    COALESCE(any_sub.SubmissionTransactionDate, irf.FirstRemittanceRaw) AS TransactionDate,
                    ca.activity_start AS ActivityStartDate,
                    any_sub.`Type` AS EncounterType,
                    (SELECT et.encounter_type_description
                     FROM crs.encounter_types et
                     WHERE et.encounter_type = TRIM(CAST(any_sub.`Type` AS CHAR))
                     LIMIT 1) AS encounter_type_description,
                    (SELECT et.patient_type
                     FROM crs.encounter_types et
                     WHERE et.encounter_type = TRIM(CAST(any_sub.`Type` AS CHAR))
                     LIMIT 1) AS patient_type,
                    any_sub.`Start` AS EncounterStartDate,
                    any_sub.`End` AS EncounterEndDate,
                    ca.activity_id AS ClaimActivityNumber,
                    ca.activity_code AS CPTCode,
                    cpt.cpt_category AS CPTCategory,
                    CAST(ca.activity_type AS CHAR) AS CPTType,
                    ca.quantity AS Quantity,
                    NULL AS OrderingClinician,
                    NULL AS OrderingClinician_Name,
                    ca.clinician_id AS Clinician,
                    cl.clinician_name AS Clinician_Name,
                    COALESCE(any_sub.ReceiverID, irf.HeaderReceiverId) AS ReceiverID,
                    recv.sender_name AS Receiver_Name,
                    COALESCE(any_sub.PayerID, irf.IDPayer) AS PayerID,
                    pay.sender_name AS Payer_Name,
                    any_sub.MemberID AS MemberID,
                    any_sub.EmiratesIDNumber AS EmiratesIDNumber,
                    irf.IDPayer AS IDPayer,
                    irf.PaymentReference AS PaymentReference,
                    COALESCE(rsa.LastPriorAuthorizationId, ca.prior_authorization_id) AS PriorAuthorizationID,
                    ca.gross_amount AS GrossAmt,
                    ca.patient_share AS PatientShare,
                    ca.net_amount AS NetAmt,
                    ca.net_amount AS InitialNetAmt,
                    dg.Diagnosis AS Diagnosis,
                    dg.PrimaryDiagnosis AS PrimaryDiagnosis,
                    DATE_FORMAT(any_sub.LastResubmissionDate, '%%d/%%m/%%Y %%H:%%i') AS LastResubmissionDate,
                    DATE_FORMAT(rsa.FirstRemittanceDate, '%%d/%%m/%%Y %%H:%%i') AS FirstRemittanceDate,
                    DATE_FORMAT(rsa.LastRemittanceDate, '%%d/%%m/%%Y %%H:%%i') AS LastRemittanceDate,
                    COALESCE(rsa.RemittedAmt, 0) AS RemittedAmt,
                    CASE
                        WHEN COALESCE(rsa.RemittedAmt, 0) > COALESCE(ca.net_amount, 0)
                            THEN 0
                        ELSE COALESCE(rsa.LastRemittedAmt, 0)
                    END AS LastRemittedAmount,
                    CASE
                        WHEN COALESCE(rsa.RemittedAmt, 0) > COALESCE(ca.net_amount, 0)
                            THEN ca.net_amount - COALESCE(rsa.RemittedAmt, 0)
                        ELSE COALESCE(rsa.InitialRejectedAmt, 0)
                    END AS InitialRejectedAmt,
                    CASE
                        WHEN rsa.activity_id IS NULL THEN 0
                        ELSE ca.net_amount - COALESCE(rsa.RemittedAmt, 0)
                    END AS RejectedAmt,
                    CASE
                        WHEN rsa.activity_id IS NULL THEN COALESCE(ca.net_amount, 0)
                        ELSE 0
                    END AS UnprocessedAmt,
                    CASE
                        WHEN ca.net_amount IS NULL OR ca.net_amount = 0 THEN 0
                        WHEN rsa.activity_id IS NULL THEN 0
                        ELSE ROUND(
                            (ca.net_amount - COALESCE(rsa.RemittedAmt, 0))
                            / ca.net_amount * 100,
                            3
                        )
                    END AS RejectionPercentage,
                    0 AS WriteOffAmt,
                    NULL AS WriteOffStatus,
                    NULL AS WriteOffComment,
                    rsa.LastDenialCode AS LastDenialCode,
                    ldr.denial_reasons AS DenialComment,
                    ldc.denial_category AS DenialCategory,
                    ldc.denial_type AS DenialType,
                    CASE
                        WHEN (
                                CASE
                                    WHEN rsa.activity_id IS NULL THEN 0
                                    ELSE ca.net_amount - COALESCE(rsa.RemittedAmt, 0)
                                END
                             ) > 0
                         AND rsa.LastDenialCode IS NULL
                            THEN 'unknown'
                        ELSE ldc.category
                    END AS LastCategory,
                    rsa.InitialDenialCode AS InitialDenialCode,
                    idr.denial_reasons AS InitialDenialComment,
                    idc.denial_category AS InitialDenialCategory,
                    idc.denial_type AS InitialDenialType,
                    idc.category AS InitialCategory,
                    COALESCE(any_sub.ResubmissionCount, 0) AS ResubmissionCount,
                    COALESCE(rc.RemittanceCount, COALESCE(rsa.RemittanceCount, 0)) AS RemittanceCount,
                    irf.RemittanceComment AS RemittanceComment,
                    NULL AS ResubmissionComment,
                    YEAR(%s) AS ClaimYear,
                    MONTH(%s) AS ClaimMonth,
                    NULL AS AllSubmissionFiles,
                    NULL AS SubmissionAllTransactionIds,
                    NULL AS LastSubmissionFile,
                    NULL AS LastSubmissionTransactionId,
                    NULL AS LastRemittanceFile,
                    rsa.LastRemittanceTransactionId AS LastRemittanceTransactionId,
                    0 AS SettledAmt,
                    'Pending' AS ReceiptStatus,
                    irf.SettlementDate AS InitialDateSettlement,
                    ? AS OfficeID,
                    any_sub.SubmissionTransactionDate AS SubmissionTransactionDate,
                    rsa.RemittanceTransactionDateRaw AS RemittanceTransactionDate,
                    irf.SettlementDate AS SettlementDate,
                    'Remitted' AS ClaimStatus,
                    CASE
                        WHEN ca.net_amount = 0
                         AND (
                                rsa.activity_id IS NULL
                                OR COALESCE(rsa.RemittedAmt, 0) = 0
                             )
                            THEN 'Fully Paid'
                        WHEN ca.net_amount IS NOT NULL AND ca.net_amount > 0
                         AND COALESCE(rsa.RemittedAmt, 0) >= ca.net_amount
                            THEN 'Fully Paid'
                        WHEN COALESCE(rsa.RemittedAmt, 0) > 0 THEN 'Partially Paid'
                        ELSE 'Rejected'
                    END AS PaymentStatus,
                    NULL AS ResubmissionType,
                    ca.activity_id AS ChainKey
                FROM %s irf
                JOIN crs.claim_activities ca
                    ON ca.claim_id = irf.first_claim_pk
                LEFT JOIN (
                    SELECT
                        sr.*,
                        ROW_NUMBER() OVER (
                            PARTITION BY sr.claim_invoice_norm
                            ORDER BY CASE
                                         WHEN v.valid_sub_pk IS NOT NULL
                                          AND sr.tableid = v.valid_sub_pk
                                             THEN 0
                                         WHEN v.valid_sub_pk IS NOT NULL
                                             THEN 1
                                         ELSE 2
                                     END,
                                     (sr.InvoiceFirstSubDate IS NULL) ASC,
                                     %s ASC,
                                     sr.tableid ASC
                        ) AS sub_rn
                    FROM %s sr
                    LEFT JOIN %s v
                        ON v.invoice_norm = sr.claim_invoice_norm
                ) any_sub
                    ON any_sub.claim_invoice_norm = irf.invoice_norm
                   AND any_sub.sub_rn = 1
                LEFT JOIN %s rsa
                    ON rsa.invoice_norm = irf.invoice_norm
                   AND rsa.activity_id = ca.activity_id
                LEFT JOIN %s dg
                    ON dg.ClaimID = any_sub.tableid
                LEFT JOIN %s rc
                    ON rc.claim_id_norm = irf.invoice_norm
                LEFT JOIN crs.offices off
                    ON off.facility_id = COALESCE(any_sub.FacilityID, irf.ClaimFacilityId)
                LEFT JOIN crs.cpt_code_categories cpt
                    ON cpt.cpt_code = ca.activity_code
                LEFT JOIN crs.clinicians cl
                    ON cl.clinicianno = ca.clinician_id
                LEFT JOIN crs.senders recv
                    ON recv.sender_id = COALESCE(any_sub.ReceiverID, irf.HeaderReceiverId)
                LEFT JOIN crs.senders pay
                    ON pay.sender_id = COALESCE(any_sub.PayerID, irf.IDPayer)
                LEFT JOIN crs.denial_codes ldc
                    ON ldc.denial_code = rsa.LastDenialCode
                LEFT JOIN crs.denial_reasons ldr
                    ON ldr.denial_code = rsa.LastDenialCode
                LEFT JOIN crs.denial_codes idc
                    ON idc.denial_code = rsa.InitialDenialCode
                LEFT JOIN crs.denial_reasons idr
                    ON idr.denial_code = rsa.InitialDenialCode
                WHERE irf.FirstRemittanceDate IS NOT NULL
                  AND (any_sub.InvoiceFirstSubDate IS NULL
                       OR irf.FirstRemittanceDate < any_sub.InvoiceFirstSubDate)
                """
                .formatted(
                        parsedRemit,
                        parsedRemit,
                        t.irf(),
                        parseDateTime("sr.SubmissionTransactionDate"),
                        t.sr(),
                        t.vsub(),
                        t.rsa(),
                        t.da(),
                        t.rc());
    }

    public static String minMaxTableIdNullSubmissionDate(ActivityReportTempTableNames t) {
        return "SELECT MIN(tableid), MAX(tableid) FROM " + t.sr() + """
                 WHERE SubmissionTransactionDate IS NULL
                    OR TRIM(SubmissionTransactionDate) = ''
                """;
    }

    /**
     * @param whereAppend SQL fragment after {@code WHERE 1 = 1} (each line typically starts with AND). Use {@code ?}
     *         placeholders; bind in the same order when executing.
     */
    public static String insertActivityReport(ActivityReportTempTableNames t, String whereAppend) {
        String wf = whereAppend == null ? "" : whereAppend;

        return """
                INSERT INTO crs.activity_report (
                    FacilityID,
                    Facility_Name,
                    InvoiceNo,
                    PatientID,
                    TransactionDate,
                    ActivityStartDate,
                    EncounterType,
                    encounter_type_description,
                    patient_type,
                    EncounterStartDate,
                    EncounterEndDate,
                    ClaimActivityNumber,
                    CPTCode,
                    CPTCategory,
                    CPTType,
                    Quantity,
                    OrderingClinician,
                    OrderingClinician_Name,
                    Clinician,
                    Clinician_Name,
                    ReceiverID,
                    Receiver_Name,
                    PayerID,
                    Payer_Name,
                    MemberID,
                    EmiratesIDNumber,
                    IDPayer,
                    PaymentReference,
                    PriorAuthorizationID,
                    GrossAmt,
                    PatientShare,
                    NetAmt,
                    InitialNetAmt,
                    Diagnosis,
                    PrimaryDiagnosis,
                    LastResubmissionDate,
                    FirstRemittanceDate,
                    LastRemittanceDate,
                    RemittedAmt,
                    LastRemittedAmount,
                    InitialRejectedAmt,
                    RejectedAmt,
                    UnprocessedAmt,
                    RejectionPercentage,
                    WriteOffAmt,
                    WriteOffStatus,
                    WriteOffComment,
                    LastDenialCode,
                    DenialComment,
                    DenialCategory,
                    DenialType,
                    LastCategory,
                    InitialDenialCode,
                    InitialDenialComment,
                    InitialDenialCategory,
                    InitialDenialType,
                    InitialCategory,
                    ResubmissionCount,
                    RemittanceCount,
                    RemittanceComment,
                    ResubmissionComment,
                    ClaimYear,
                    ClaimMonth,
                    AllSubmissionFiles,
                    SubmissionAllTransactionIds,
                    LastSubmissionFile,
                    LastSubmissionTransactionId,
                    LastRemittanceFile,
                    LastRemittanceTransactionId,
                    SettledAmt,
                    ReceiptStatus,
                    InitialDateSettlement,
                    OfficeID,
                    SubmissionTransactionDate,
                    RemittanceTransactionDate,
                    SettlementDate,
                    ClaimStatus,
                    PaymentStatus,
                    ResubmissionType,
                    ChainKey
                )
                SELECT
                    d.FacilityID,
                    d.Facility_Name,
                    d.InvoiceNo,
                    d.PatientID,
                    d.TransactionDate,
                    d.ActivityStartDate,
                    d.EncounterType,
                    d.encounter_type_description,
                    d.patient_type,
                    d.EncounterStartDate,
                    d.EncounterEndDate,
                    d.ClaimActivityNumber,
                    d.CPTCode,
                    d.CPTCategory,
                    d.CPTType,
                    d.Quantity,
                    d.OrderingClinician,
                    d.OrderingClinician_Name,
                    d.Clinician,
                    d.Clinician_Name,
                    d.ReceiverID,
                    d.Receiver_Name,
                    d.PayerID,
                    d.Payer_Name,
                    d.MemberID,
                    d.EmiratesIDNumber,
                    d.IDPayer,
                    d.PaymentReference,
                    d.PriorAuthorizationID,
                    d.GrossAmt,
                    d.PatientShare,
                    d.NetAmt,
                    d.InitialNetAmt,
                    d.Diagnosis,
                    d.PrimaryDiagnosis,
                    d.LastResubmissionDate,
                    d.FirstRemittanceDate,
                    d.LastRemittanceDate,
                    d.RemittedAmt,
                    d.LastRemittedAmount,
                    d.InitialRejectedAmt,
                    d.RejectedAmt,
                    d.UnprocessedAmt,
                    d.RejectionPercentage,
                    d.WriteOffAmt,
                    d.WriteOffStatus,
                    d.WriteOffComment,
                    d.LastDenialCode,
                    d.DenialComment,
                    d.DenialCategory,
                    d.DenialType,
                    CASE
                        WHEN d.RejectedAmt > 0 AND d.LastDenialCode IS NULL
                            THEN 'unknown'
                        ELSE d.LastCategory
                    END AS LastCategory,
                    d.InitialDenialCode,
                    d.InitialDenialComment,
                    d.InitialDenialCategory,
                    d.InitialDenialType,
                    d.InitialCategory,
                    d.ResubmissionCount,
                    d.RemittanceCount,
                    d.RemittanceComment,
                    d.ResubmissionComment,
                    d.ClaimYear,
                    d.ClaimMonth,
                    d.AllSubmissionFiles,
                    d.SubmissionAllTransactionIds,
                    d.LastSubmissionFile,
                    d.LastSubmissionTransactionId,
                    d.LastRemittanceFile,
                    d.LastRemittanceTransactionId,
                    d.SettledAmt,
                    d.ReceiptStatus,
                    d.InitialDateSettlement,
                    d.OfficeID,
                    d.SubmissionTransactionDate,
                    d.RemittanceTransactionDate,
                    d.SettlementDate,
                    d.ClaimStatus,
                    CASE
                        WHEN d.NetAmt = 0 AND d.RejectedAmt = 0
                            THEN 'Fully Paid'
                        ELSE d.PaymentStatus
                    END AS PaymentStatus,
                    d.ResubmissionType,
                    d.ChainKey
                FROM (
                    SELECT
                        arr2.*,
                        ROW_NUMBER() OVER (
                            PARTITION BY
                                arr2.InvoiceNo,
                                CASE
                                    WHEN arr2.__rinvc_invoice_norm IS NOT NULL
                                     AND arr2.__react_activity_id IS NULL
                                        THEN arr2.ClaimActivityNumber
                                    ELSE arr2.ChainKey
                                END
                            ORDER BY CASE
                                         WHEN arr2.ClaimActivityNumber REGEXP '^[0-9]+$'
                                             THEN CAST(arr2.ClaimActivityNumber AS UNSIGNED)
                                         ELSE 0
                                     END DESC,
                                     %s DESC,
                                     arr2.__dedup_tiebreak DESC
                        ) AS __dedup_rn
                    FROM (
                        SELECT
                            arr.*
                        FROM (
                        SELECT
                            sc.FacilityID AS FacilityID,
                            off.office_name AS Facility_Name,
                            sc.ClaimInvoiceID AS InvoiceNo,
                            sc.PatientID AS PatientID,
                            sc.SubmissionTransactionDate AS TransactionDate,
                            sa.Start AS ActivityStartDate,
                            sc.`Type` AS EncounterType,
                            (SELECT et.encounter_type_description
                             FROM crs.encounter_types et
                             WHERE et.encounter_type = TRIM(CAST(sc.`Type` AS CHAR))
                             LIMIT 1) AS encounter_type_description,
                            (SELECT et.patient_type
                             FROM crs.encounter_types et
                             WHERE et.encounter_type = TRIM(CAST(sc.`Type` AS CHAR))
                             LIMIT 1) AS patient_type,
                            sc.`Start` AS EncounterStartDate,
                            sc.End AS EncounterEndDate,
                            sa.ActivityID AS ClaimActivityNumber,
                            sa.Code AS CPTCode,
                            cpt.cpt_category AS CPTCategory,
                            sa.Type AS CPTType,
                            sa.Quantity AS Quantity,
                            NULL AS OrderingClinician,
                            NULL AS OrderingClinician_Name,
                            sa.Clinician AS Clinician,
                            cl.clinician_name AS Clinician_Name,
                            sc.ReceiverID AS ReceiverID,
                            recv.sender_name AS Receiver_Name,
                            sc.PayerID AS PayerID,
                            pay.sender_name AS Payer_Name,
                            sc.MemberID AS MemberID,
                            sc.EmiratesIDNumber AS EmiratesIDNumber,
                            rs.IDPayer AS IDPayer,
                            rs.PaymentReference AS PaymentReference,
                            COALESCE(rs.RemPriorAuthorizationID, sa.PriorAuthorizationID) AS PriorAuthorizationID,
                            ca.gross_amount AS GrossAmt,
                            ca.patient_share AS PatientShare,
                            CASE
                                WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                 AND cs.ChainInitialActivityID IS NOT NULL
                                 AND cs.ChainInitialActivityID <> sa.ActivityID
                                    THEN sa.Net
                                ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                            END AS NetAmt,
                            CASE
                                WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                 AND cs.ChainInitialActivityCode IS NOT NULL
                                 AND cs.ChainInitialActivityCode <> sa.Code
                                    THEN 0
                                ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                            END AS InitialNetAmt,
                            dg.Diagnosis AS Diagnosis,
                            dg.PrimaryDiagnosis AS PrimaryDiagnosis,
                            DATE_FORMAT(sc.LastResubmissionDate, '%%d/%%m/%%Y %%H:%%i') AS LastResubmissionDate,
                            DATE_FORMAT(rs.FirstRemittanceDate, '%%d/%%m/%%Y %%H:%%i') AS FirstRemittanceDate,
                            DATE_FORMAT(rs.LastRemittanceDate, '%%d/%%m/%%Y %%H:%%i') AS LastRemittanceDate,
                            CASE
                                WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                 AND cs.ChainInitialActivityID IS NOT NULL
                                 AND cs.ChainInitialActivityID <> sa.ActivityID
                                 AND COALESCE(sa.Net, 0) = COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                 AND cs.ChainInitialActivityCode IS NOT NULL
                                 AND cs.ChainInitialActivityCode <> sa.Code
                                    THEN COALESCE(cs.ChainPostInitialRemittedAmt, 0)
                                ELSE COALESCE(cs.ChainRemittedAmt, 0)
                            END AS RemittedAmt,
                            CASE
                                WHEN COALESCE(cs.ChainRemittedAmt, 0) > CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END
                                    THEN 0
                                ELSE COALESCE(cs.ChainLastRemittedAmount, 0)
                            END AS LastRemittedAmount,
                            CASE
                                WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                 AND cs.ChainInitialActivityCode IS NOT NULL
                                 AND cs.ChainInitialActivityCode <> sa.Code
                                    THEN 0
                                WHEN COALESCE(cs.ChainInitialSubmissionHasRemit, 0) = 1
                                    THEN COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                         - COALESCE(cs.ChainInitialSubmissionRemittedAmt, 0)
                                ELSE COALESCE(cs.ChainInitialRejectedAmt, 0)
                            END AS InitialRejectedAmt,
                            CASE
                                WHEN COALESCE(shr.SubmissionHasRemittance, 0) = 1
                                 AND COALESCE(cs.ChainHasAnyRemittance, 0) = 0
                                    THEN CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END
                                WHEN COALESCE(cs.ChainHasAnyRemittance, 0) = 0 THEN 0
                                WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                 AND cs.ChainInitialActivityID IS NOT NULL
                                 AND cs.ChainInitialActivityID <> sa.ActivityID
                                 AND COALESCE(sa.Net, 0) = COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                 AND cs.ChainInitialActivityCode IS NOT NULL
                                 AND cs.ChainInitialActivityCode <> sa.Code
                                    THEN sa.Net - COALESCE(cs.ChainPostInitialRemittedAmt, 0)
                                ELSE CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END - COALESCE(cs.ChainRemittedAmt, 0)
                            END AS RejectedAmt,
                            CASE
                                WHEN COALESCE(shr.SubmissionHasRemittance, 0) = 1 THEN 0
                                WHEN COALESCE(cs.ChainHasAnyRemittance, 0) = 0
                                    THEN CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END
                                ELSE 0
                            END AS UnprocessedAmt,
                            CASE
                                WHEN COALESCE(shr.SubmissionHasRemittance, 0) = 1
                                 AND COALESCE(cs.ChainHasAnyRemittance, 0) = 0
                                    THEN 100.000
                                WHEN COALESCE(cs.ChainHasAnyRemittance, 0) = 0 THEN 0
                                ELSE ROUND(
                                    (CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END - COALESCE(cs.ChainRemittedAmt, 0))
                                    / NULLIF(CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END, 0) * 100,
                                    3
                                )
                            END AS RejectionPercentage,
                            0 AS WriteOffAmt,
                            NULL AS WriteOffStatus,
                            NULL AS WriteOffComment,
                            COALESCE(rs.LastDenialCode, cs.ChainLastDenialCode) AS LastDenialCode,
                            ldr.denial_reasons AS DenialComment,
                            ldc.denial_category AS DenialCategory,
                            ldc.denial_type AS DenialType,
                            ldc.category AS LastCategory,
                            COALESCE(rs.InitialDenialCode, cs.ChainInitialDenialCode) AS InitialDenialCode,
                            idr.denial_reasons AS InitialDenialComment,
                            idc.denial_category AS InitialDenialCategory,
                            idc.denial_type AS InitialDenialType,
                            idc.category AS InitialCategory,
                            sc.ResubmissionCount AS ResubmissionCount,
                            COALESCE(rc.RemittanceCount, 0) AS RemittanceCount,
                            rs.RemittanceComment AS RemittanceComment,
                            NULL AS ResubmissionComment,
                            YEAR(%s) AS ClaimYear,
                            MONTH(%s) AS ClaimMonth,
                            NULL AS AllSubmissionFiles,
                            NULL AS SubmissionAllTransactionIds,
                            NULL AS LastSubmissionFile,
                            NULL AS LastSubmissionTransactionId,
                            NULL AS LastRemittanceFile,
                            rs.LastRemittanceTransactionId AS LastRemittanceTransactionId,
                            0 AS SettledAmt,
                            'Pending' AS ReceiptStatus,
                            rs.SettlementDate AS InitialDateSettlement,
                            sc.OfficeID AS OfficeID,
                            sc.SubmissionTransactionDate AS SubmissionTransactionDate,
                            rs.RemittanceTransactionDate AS RemittanceTransactionDate,
                            rs.SettlementDate AS SettlementDate,
                            CASE
                                WHEN COALESCE(shr.SubmissionHasRemittance, 0) = 1
                                  OR COALESCE(cs.ChainHasAnyRemittance, 0) > 0 THEN 'Remitted'
                                ELSE 'Submitted'
                            END AS ClaimStatus,
                            CASE
                                WHEN CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END > 0
                                 AND COALESCE(cs.ChainRemittedAmt, 0) >= CASE
                                        WHEN LOWER(COALESCE(sc.ResubmissionType, '')) = 'correction'
                                         AND cs.ChainInitialActivityID IS NOT NULL
                                         AND cs.ChainInitialActivityID <> sa.ActivityID
                                            THEN sa.Net
                                        ELSE COALESCE(cs.ChainInitialNetAmt, sa.Net)
                                    END
                                    THEN 'Fully Paid'
                                WHEN COALESCE(cs.ChainRemittedAmt, 0) > 0 THEN 'Partially Paid'
                                WHEN COALESCE(cs.ChainHasAnyRemittance, 0) > 0 THEN 'Rejected'
                                WHEN COALESCE(shr.SubmissionHasRemittance, 0) = 1 THEN 'Rejected'
                                ELSE 'Pending'
                            END AS PaymentStatus,
                            sc.ResubmissionType AS ResubmissionType,
                            CASE
                                WHEN rinvc.invoice_norm IS NOT NULL AND react.ActivityID IS NULL
                                    THEN sa.ActivityID
                                ELSE COALESCE(cs.chain_key, sa.ActivityID)
                            END AS ChainKey,
                            rinvc.invoice_norm AS __rinvc_invoice_norm,
                            react.ActivityID AS __react_activity_id,
                            sc.tableid AS __dedup_tiebreak
                        FROM %s sc
                        JOIN crs.submissionactivity sa
                            ON sa.ClaimID = sc.tableid
                        LEFT JOIN %s dg
                            ON dg.ClaimID = sc.tableid
                        LEFT JOIN %s rs
                            ON rs.sub_claim_pk = sc.tableid
                           AND rs.activity_id = sa.ActivityID
                        LEFT JOIN %s rc
                            ON rc.claim_id_norm = sc.claim_invoice_norm
                        LEFT JOIN %s cs
                            ON cs.sub_claim_pk = sc.tableid
                           AND cs.ActivityID = sa.ActivityID
                        LEFT JOIN %s shr
                            ON shr.sub_claim_pk = sc.tableid
                        LEFT JOIN %s cinvc
                            ON cinvc.OfficeID = sc.OfficeID
                           AND cinvc.invoice_norm = sc.claim_invoice_norm
                        LEFT JOIN %s cact
                            ON cact.OfficeID = sc.OfficeID
                           AND cact.invoice_norm = sc.claim_invoice_norm
                           AND cact.ActivityID = sa.ActivityID
                        LEFT JOIN %s rinvc
                            ON rinvc.OfficeID = sc.OfficeID
                           AND rinvc.invoice_norm = sc.claim_invoice_norm
                        LEFT JOIN %s react
                            ON react.OfficeID = sc.OfficeID
                           AND react.invoice_norm = sc.claim_invoice_norm
                           AND react.ActivityID = sa.ActivityID
                        LEFT JOIN %s irf
                            ON irf.invoice_norm = sc.claim_invoice_norm
                        LEFT JOIN crs.claim_activities ca
                            ON ca.claim_id = irf.first_claim_pk
                           AND ca.activity_id = sa.ActivityID
                        LEFT JOIN crs.offices off
                            ON off.facility_id = sc.FacilityID
                        LEFT JOIN crs.cpt_code_categories cpt
                            ON cpt.cpt_code = sa.Code
                        LEFT JOIN crs.clinicians cl
                            ON cl.clinicianno = sa.Clinician
                        LEFT JOIN crs.senders recv
                            ON recv.sender_id = sc.ReceiverID
                        LEFT JOIN crs.senders pay
                            ON pay.sender_id = sc.PayerID
                        LEFT JOIN crs.denial_codes ldc
                            ON ldc.denial_code = COALESCE(rs.LastDenialCode, cs.ChainLastDenialCode)
                        LEFT JOIN crs.denial_reasons ldr
                            ON ldr.denial_code = COALESCE(rs.LastDenialCode, cs.ChainLastDenialCode)
                        LEFT JOIN crs.denial_codes idc
                            ON idc.denial_code = COALESCE(rs.InitialDenialCode, cs.ChainInitialDenialCode)
                        LEFT JOIN crs.denial_reasons idr
                            ON idr.denial_code = COALESCE(rs.InitialDenialCode, cs.ChainInitialDenialCode)
                        WHERE 1 = 1
                          AND (
                                irf.FirstRemittanceDate IS NULL
                             OR (sc.InvoiceFirstSubDate IS NOT NULL
                                 AND sc.InvoiceFirstSubDate <= irf.FirstRemittanceDate)
                          )
                          AND (
                                cinvc.invoice_norm IS NULL
                             OR cact.ActivityID IS NOT NULL
                          )
                          AND NOT EXISTS (
                                SELECT 1
                                FROM %s fsup
                                WHERE fsup.superseded_pk = sc.tableid
                          )
                        %s
                        ) arr
                    ) arr2
                ) d
                WHERE d.__dedup_rn = 1
                """
                .formatted(
                        parseDateTime("arr2.SubmissionTransactionDate"),
                        parseDateTime("sc.SubmissionTransactionDate"),
                        parseDateTime("sc.SubmissionTransactionDate"),
                        t.sr(),
                        t.da(),
                        t.rs(),
                        t.rc(),
                        t.cs(),
                        t.shr(),
                        t.cinvc(),
                        t.cact(),
                        t.rinvc(),
                        t.react(),
                        t.irf(),
                        t.fsup(),
                        wf);
    }
}
