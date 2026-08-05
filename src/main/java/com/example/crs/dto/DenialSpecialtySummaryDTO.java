package com.example.crs.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DenialSpecialtySummaryDTO {

    @JsonProperty("specialty")
    private String specialty;

    @JsonProperty("claimed_amount")
    private BigDecimal claimedAmount;

    @JsonProperty("denial_amount")
    private BigDecimal denialAmount;

    @JsonProperty("denial_percentage")
    private BigDecimal denialPercentage;

    @JsonProperty("technical_denial_amount")
    private BigDecimal technicalDenialAmount;

    @JsonProperty("technical_denial_percentage")
    private BigDecimal technicalDenialPercentage;

    @JsonProperty("medical_denial_amount")
    private BigDecimal medicalDenialAmount;

    @JsonProperty("medical_denial_percentage")
    private BigDecimal medicalDenialPercentage;

    // Combined: Administrative + Other
    @JsonProperty("administrative_denial_amount")
    private BigDecimal administrativeDenialAmount;

    @JsonProperty("administrative_denial_percentage")
    private BigDecimal administrativeDenialPercentage;

    // Kept for backward-compatibility (merged into `administrative_*`)
    @JsonProperty("other_denial_amount")
    private BigDecimal otherDenialAmount;

    @JsonProperty("other_denial_percentage")
    private BigDecimal otherDenialPercentage;
}

