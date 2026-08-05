package com.example.crs.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.DenialSpecialtySummaryDTO;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class DenialSummaryService {

    @PersistenceContext
    private EntityManager entityManager;

    private static final List<String> ALL_SPECIALTIES = List.of(
            "Dental",
            "Supplies",
            "Equipment",
            "Implants",
            "Lab",
            "Cardiology",
            "Radiology",
            "Other"
    );

    @Transactional(readOnly = true)
    public List<DenialSpecialtySummaryDTO> getDenialSummaryBySpecialty() {
        return getDenialSummaryBySpecialtyInternal(null);
    }

    @Transactional(readOnly = true)
    public List<DenialSpecialtySummaryDTO> getDenialSummaryBySpecialtyByOffice(Long officeId) {
        return getDenialSummaryBySpecialtyInternal(officeId);
    }

    private List<DenialSpecialtySummaryDTO> getDenialSummaryBySpecialtyInternal(Long officeId) {
        // Specialty classification based on claim_activities.activity_code
        String specialtyCase = "CASE " +
                "WHEN ca.activity_code LIKE 'D%' THEN 'Dental' " +
                "WHEN ca.activity_code LIKE 'A%' THEN 'Supplies' " +
                "WHEN ca.activity_code LIKE 'E%' THEN 'Equipment' " +
                "WHEN ca.activity_code LIKE 'L%' THEN 'Implants' " +
                "WHEN ca.activity_code REGEXP '^[0-9]{5}$' AND ca.activity_code BETWEEN '80000' AND '89999' THEN 'Lab' " +
                "WHEN ca.activity_code REGEXP '^[0-9]{5}$' AND ca.activity_code BETWEEN '90000' AND '99999' THEN 'Cardiology' " +
                "WHEN ca.activity_code REGEXP '^[0-9]{5}$' AND ca.activity_code BETWEEN '70000' AND '79999' THEN 'Radiology' " +
                "ELSE 'Other' END";

        // Normalize denial_types into {Medical, Technical, Administrative, Other}
        String denialCategoryCase = "CASE " +
                "WHEN dc.denial_type IS NULL OR dc.denial_type = '' THEN 'Other' " +
                "WHEN LOWER(dc.denial_type) LIKE '%medical%' THEN 'Medical' " +
                "WHEN LOWER(dc.denial_type) LIKE '%administrative%' THEN 'Administrative' " +
                "WHEN LOWER(dc.denial_type) LIKE '%technical%' THEN 'Technical' " +
                "ELSE 'Other' END";

        String queryStr = "SELECT " +
                specialtyCase + " AS specialty, " +
                "SUM(COALESCE(ca.net_amount, 0)) AS claimed_amount, " +
                "SUM(CASE WHEN ca.denial_code IS NOT NULL AND ca.denial_code <> '' THEN COALESCE(ca.net_amount, 0) ELSE 0 END) AS denial_amount, " +
                "SUM(CASE WHEN ca.denial_code IS NOT NULL AND ca.denial_code <> '' AND (" + denialCategoryCase + ") = 'Technical' THEN COALESCE(ca.net_amount, 0) ELSE 0 END) AS technical_denial_amount, " +
                "SUM(CASE WHEN ca.denial_code IS NOT NULL AND ca.denial_code <> '' AND (" + denialCategoryCase + ") = 'Medical' THEN COALESCE(ca.net_amount, 0) ELSE 0 END) AS medical_denial_amount, " +
                "SUM(CASE WHEN ca.denial_code IS NOT NULL AND ca.denial_code <> '' AND (" + denialCategoryCase + ") = 'Administrative' THEN COALESCE(ca.net_amount, 0) ELSE 0 END) AS administrative_denial_amount, " +
                "SUM(CASE WHEN ca.denial_code IS NOT NULL AND ca.denial_code <> '' AND (" + denialCategoryCase + ") = 'Other' THEN COALESCE(ca.net_amount, 0) ELSE 0 END) AS other_denial_amount " +
                "FROM claim_activities ca " +
                "INNER JOIN claims c ON ca.claim_id = c.id " +
                "INNER JOIN remittance_header rh ON c.remittance_header_id = rh.id " +
                "LEFT JOIN denial_codes dc ON ca.denial_code = dc.denial_code " +
                (officeId != null ? "WHERE rh.office_id = :officeId " : "") +
                "GROUP BY 1";

        try {
            Query query = entityManager.createNativeQuery(queryStr);
            if (officeId != null) {
                query.setParameter("officeId", officeId);
            }
            @SuppressWarnings("unchecked")
            List<Object[]> rows = query.getResultList();

            Map<String, DenialSpecialtySummaryDTO> bySpecialty = new HashMap<>();
            for (Object[] row : rows) {
                String specialty = (String) row[0];

                BigDecimal claimedAmount = toBigDecimal(row[1]);
                BigDecimal denialAmount = toBigDecimal(row[2]);
                BigDecimal technicalDenialAmount = toBigDecimal(row[3]);
                BigDecimal medicalDenialAmount = toBigDecimal(row[4]);
                BigDecimal administrativeDenialAmount = toBigDecimal(row[5]);
                BigDecimal otherDenialAmount = toBigDecimal(row[6]);
                BigDecimal administrativeAndOtherAmount = administrativeDenialAmount.add(otherDenialAmount);
                BigDecimal administrativeAndOtherPercentage = calcPercent(administrativeAndOtherAmount, claimedAmount);

                BigDecimal denialPercentage = calcPercent(denialAmount, claimedAmount);
                BigDecimal technicalDenialPercentage = calcPercent(technicalDenialAmount, claimedAmount);
                BigDecimal medicalDenialPercentage = calcPercent(medicalDenialAmount, claimedAmount);

                bySpecialty.put(specialty, new DenialSpecialtySummaryDTO(
                        specialty,
                        claimedAmount,
                        denialAmount,
                        denialPercentage,
                        technicalDenialAmount,
                        technicalDenialPercentage,
                        medicalDenialAmount,
                        medicalDenialPercentage,
                        administrativeAndOtherAmount,
                        administrativeAndOtherPercentage,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO
                ));
            }

            List<DenialSpecialtySummaryDTO> result = new ArrayList<>();
            for (String specialty : ALL_SPECIALTIES) {
                DenialSpecialtySummaryDTO dto = bySpecialty.get(specialty);
                if (dto == null) {
                    dto = new DenialSpecialtySummaryDTO(
                            specialty,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO,
                            BigDecimal.ZERO
                    );
                }
                result.add(dto);
            }

            return result;
        } catch (Exception e) {
            log.error("Error calculating denial summary by specialty: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    private BigDecimal calcPercent(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        if (numerator == null) {
            numerator = BigDecimal.ZERO;
        }
        return numerator
                .divide(denominator, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        try {
            return new BigDecimal(value.toString());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
}

