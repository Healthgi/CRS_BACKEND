package com.example.crs.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DoctorListOverviewDTO {

    private Integer year;
    private String searchOn;
    private List<Long> officeIds;
    private List<DoctorListItemDTO> doctors;
}
