package com.example.crs.dto;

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
public class DoctorListItemDTO {

    @JsonProperty("clinician_id")
    private String clinicianId;

    @JsonProperty("clinician_name")
    private String clinicianName;

    private String department;
}
