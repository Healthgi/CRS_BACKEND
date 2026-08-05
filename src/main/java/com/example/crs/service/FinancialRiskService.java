package com.example.crs.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.FinancialRiskMonthPointDTO;
import com.example.crs.dto.FinancialRiskOverviewDTO;
import com.example.crs.dto.FinancialRiskSettlementPointDTO;
import com.example.crs.dto.WriteoffCategoryDTO;
import com.example.crs.util.OfficeIdUtils;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.extern.slf4j.Slf4j;

/**
 * Financial Risk dashboard from {@code activity_report}: write-off, unprocessed outstanding,
 * and settlement tracking, filtered by {@code searchOn} date column.
 */
@Service
@Slf4j
public class FinancialRiskService {

    private static final Set<String> ALLOWED_SEARCH_ON = Set.of(
            "SubmissionTransactionDate",
            "RemittanceTransactionDate",
            "SettlementDate",
            "EncounterStartDate",
            "EncounterEndDate");

    private static final String[] MONTH_LABELS = {
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    };

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    @Cacheable(
            cacheNames = "financialRiskOverview",
            key = "#year + '-' + #searchOn + '-' + (#officeIds != null && !#officeIds.isEmpty() ? #officeIds.toString() : 'all')")
    public FinancialRiskOverviewDTO getOverview(Integer year, List<Long> officeIds, String searchOn) {
        validate(year, searchOn);
        String dateExpr = getDateExpression(searchOn.trim());

        Map<Integer, MonthMetrics> byMonth = queryByMonth(year, officeIds, dateExpr);
        List<WriteoffCategoryDTO> writeoffByCategory = queryWriteoffByCategory(year, officeIds, dateExpr);

        List<FinancialRiskMonthPointDTO> writeoffByMonth = new ArrayList<>(12);
        List<FinancialRiskMonthPointDTO> unprocessedTrend = new ArrayList<>(12);
        List<FinancialRiskSettlementPointDTO> settlementTracking = new ArrayList<>(12);

        for (int m = 1; m <= 12; m++) {
            MonthMetrics metrics = byMonth.getOrDefault(m, MonthMetrics.zero());
            String label = MONTH_LABELS[m - 1];
            String yearMonth = String.format("%04d-%02d", year, m);

            writeoffByMonth.add(FinancialRiskMonthPointDTO.builder()
                    .month(label)
                    .yearMonth(yearMonth)
                    .amount(scale(metrics.writeoffAmt))
                    .build());

            unprocessedTrend.add(FinancialRiskMonthPointDTO.builder()
                    .month(label)
                    .yearMonth(yearMonth)
                    .amount(scale(metrics.unprocessedAmt))
                    .build());

            settlementTracking.add(FinancialRiskSettlementPointDTO.builder()
                    .month(label)
                    .yearMonth(yearMonth)
                    .settled(scale(metrics.remittedAmt))
                    .pending(scale(metrics.unprocessedAmt))
                    .build());
        }

        return FinancialRiskOverviewDTO.builder()
                .year(year)
                .searchOn(searchOn.trim())
                .officeIds(officeIds)
                .writeoffByMonth(writeoffByMonth)
                .writeoffByCategory(writeoffByCategory)
                .unprocessedTrend(unprocessedTrend)
                .settlementTracking(settlementTracking)
                .build();
    }

    private Map<Integer, MonthMetrics> queryByMonth(Integer year, List<Long> officeIds, String dateExpr) {
        String sql = """
                SELECT MONTH(%s) AS month_num,
                       COALESCE(SUM(ar.WriteOffAmt), 0),
                       COALESCE(SUM(ar.UnprocessedAmt), 0),
                       COALESCE(SUM(ar.RemittedAmt), 0)
                FROM activity_report ar
                WHERE YEAR(%s) = :year
                %s
                GROUP BY MONTH(%s)
                ORDER BY month_num
                """.formatted(dateExpr, dateExpr, officeFilter(officeIds), dateExpr);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("year", year);
        OfficeIdUtils.bindOfficeFilter(query, officeIds);

        Map<Integer, MonthMetrics> result = new HashMap<>();
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        for (Object[] row : rows) {
            Integer monthNum = toInteger(row[0]);
            if (monthNum == null || monthNum < 1 || monthNum > 12) {
                continue;
            }
            result.put(monthNum, new MonthMetrics(
                    toBigDecimal(row[1]),
                    toBigDecimal(row[2]),
                    toBigDecimal(row[3])));
        }
        return result;
    }

    private List<WriteoffCategoryDTO> queryWriteoffByCategory(Integer year, List<Long> officeIds, String dateExpr) {
        String sql = """
                SELECT CASE
                           WHEN UPPER(TRIM(ar.DenialCategory)) = 'MEDICAL' THEN 'Medical'
                           WHEN UPPER(TRIM(ar.DenialCategory)) = 'TECHNICAL' THEN 'Technical'
                           ELSE 'Administrative'
                       END AS category,
                       COALESCE(SUM(ar.NetAmt), 0) - COALESCE(SUM(ar.UnprocessedAmt), 0) AS processed_amount,
                       COALESCE(SUM(ar.RemittedAmt), 0) AS paid_amount,
                       COALESCE(SUM(ar.WriteOffAmt), 0) AS writeoff_amount
                FROM activity_report ar
                WHERE YEAR(%s) = :year
                %s
                GROUP BY category
                ORDER BY FIELD(category, 'Medical', 'Technical', 'Administrative')
                """.formatted(dateExpr, officeFilter(officeIds));

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("year", year);
        OfficeIdUtils.bindOfficeFilter(query, officeIds);

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();

        List<WriteoffCategoryDTO> categories = new ArrayList<>();
        BigDecimal totalProcessed = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalWriteoff = BigDecimal.ZERO;

        for (Object[] row : rows) {
            BigDecimal processed = scale(toBigDecimal(row[1]));
            BigDecimal paid = scale(toBigDecimal(row[2]));
            BigDecimal writeoff = scale(toBigDecimal(row[3]));
            categories.add(new WriteoffCategoryDTO(
                    row[0] != null ? row[0].toString() : "Administrative",
                    processed,
                    paid,
                    writeoff));
            totalProcessed = totalProcessed.add(processed);
            totalPaid = totalPaid.add(paid);
            totalWriteoff = totalWriteoff.add(writeoff);
        }

        if (!categories.isEmpty()) {
            categories.add(new WriteoffCategoryDTO(
                    "Total",
                    scale(totalProcessed),
                    scale(totalPaid),
                    scale(totalWriteoff)));
        }
        return categories;
    }

    private void validate(Integer year, String searchOn) {
        if (year == null) {
            throw new IllegalArgumentException("year is required");
        }
        if (year < 1900 || year > 3000) {
            throw new IllegalArgumentException("year is out of valid range");
        }
        if (searchOn == null || searchOn.isBlank()) {
            throw new IllegalArgumentException("searchOn is required");
        }
        if (!ALLOWED_SEARCH_ON.contains(searchOn.trim())) {
            throw new IllegalArgumentException(
                    "Invalid searchOn. Allowed: " + String.join(", ", ALLOWED_SEARCH_ON));
        }
    }

    private String getDateExpression(String searchOn) {
        return switch (searchOn) {
            case "SubmissionTransactionDate" -> dateExpr("ar.SubmissionTransactionDate");
            case "RemittanceTransactionDate" -> dateExpr("ar.RemittanceTransactionDate");
            case "SettlementDate" -> dateExpr("ar.SettlementDate");
            case "EncounterStartDate" -> dateExpr("ar.EncounterStartDate");
            case "EncounterEndDate" -> dateExpr("ar.EncounterEndDate");
            default -> throw new IllegalArgumentException("Invalid searchOn value");
        };
    }

    private static String dateExpr(String column) {
        return "DATE(COALESCE("
                + "STR_TO_DATE(" + column + ", '%Y-%m-%d %H:%i:%s'),"
                + "STR_TO_DATE(" + column + ", '%Y-%m-%d'),"
                + "STR_TO_DATE(" + column + ", '%d/%m/%Y %H:%i'),"
                + "STR_TO_DATE(" + column + ", '%d/%m/%Y')"
                + "))";
    }

    private static String officeFilter(List<Long> officeIds) {
        return OfficeIdUtils.officeFilter(officeIds);
    }

    private static BigDecimal scale(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static Integer toInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.valueOf(value.toString());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(value.toString());
    }

    private record MonthMetrics(BigDecimal writeoffAmt, BigDecimal unprocessedAmt, BigDecimal remittedAmt) {
        static MonthMetrics zero() {
            return new MonthMetrics(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }
}
