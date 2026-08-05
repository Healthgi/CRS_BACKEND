package com.example.crs.dto;

import java.math.BigDecimal;
import java.util.List;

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
public class DoctorMedicalCptDenialSummaryOverviewDTO {

    private Integer year;
    private String searchOn;
    private List<Long> officeIds;

    @JsonProperty("clinician_id")
    private String clinicianId;

    /** Always MEDICAL for this endpoint. */
    private String category;

    @JsonProperty("grand_total_rejected_amount")
    private BigDecimal grandTotalRejectedAmount;

    private List<DoctorMedicalCptDenialSummaryRowDTO> rows;
}
