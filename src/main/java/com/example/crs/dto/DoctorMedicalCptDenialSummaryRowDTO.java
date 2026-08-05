package com.example.crs.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DoctorMedicalCptDenialSummaryRowDTO {

    @JsonProperty("cpt_code")
    private String cptCode;

    /** From cpt_code_categories.cpt_category (same as /api/cpt-code-categories/by-code/{code}). */
    @JsonProperty("cpt_description")
    private String cptDescription;

    @JsonProperty("rejected_amount")
    private BigDecimal rejectedAmount;
}
