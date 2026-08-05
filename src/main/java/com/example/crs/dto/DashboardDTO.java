package com.example.crs.dto;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DashboardDTO {
    private String month; // e.g., "Jan", "Feb", "Mar", etc. or "Total"
    private String yearMonth; // e.g., "2024-01" for sorting
    private BigDecimal claimedAmount;
    private BigDecimal processedAmount;
    private BigDecimal paidAmount;
    private BigDecimal initialRejectedAmount;
    private BigDecimal initialRejectedPercentage;
    private BigDecimal currentRejectedAmount;
    private BigDecimal currentRejectedPercentage;
    private BigDecimal unprocessedAmount;
    private BigDecimal processedAmountPercentage;
    private BigDecimal contribution;
    private BigDecimal currentMedicalRejectedAmount;
    private BigDecimal medicalRejectedPercentage;
    private BigDecimal currentTechnicalRejectedAmount;
    private BigDecimal technicalRejectedPercentage;
    private BigDecimal medicalDenialsRR;
    private BigDecimal technicalDenialRR;
}

