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
public class InsuranceRejectionPatientTypeGroupDTO {

    /** IP or OP */
    private String label;

    @JsonProperty("display_name")
    private String displayName;

    /** Month rows (Jan–Dec) followed by Total for this patient type. */
    private List<InsuranceRejectionRowDTO> months;
}
