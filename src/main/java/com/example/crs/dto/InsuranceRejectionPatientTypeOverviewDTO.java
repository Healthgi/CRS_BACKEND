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
public class InsuranceRejectionPatientTypeOverviewDTO {

    private Integer year;

    @JsonProperty("search_on")
    private String searchOn;

    @JsonProperty("office_id")
    private List<Long> officeIds;

    /** IP then OP; each has month rows + Total. */
    @JsonProperty("patient_types")
    private List<InsuranceRejectionPatientTypeGroupDTO> patientTypes;
}
