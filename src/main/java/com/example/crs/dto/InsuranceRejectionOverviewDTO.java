package com.example.crs.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InsuranceRejectionOverviewDTO {

    private Integer year;

    @JsonProperty("search_on")
    private String searchOn;

    @JsonProperty("office_id")
    private List<Long> officeIds;

    /** Month rows (Jan–Dec) followed by year Total. */
    private List<InsuranceRejectionRowDTO> months;

    /** IP, OP, then Total (IP + OP). */
    @JsonProperty("patient_types")
    private List<InsuranceRejectionRowDTO> patientTypes;
}
