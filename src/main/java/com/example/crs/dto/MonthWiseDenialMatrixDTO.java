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
public class MonthWiseDenialMatrixDTO {

    private Integer year;

    @JsonProperty("search_on")
    private String searchOn;

    @JsonProperty("office_id")
    private List<Long> officeIds;

    /** Column headers: JAN … DEC */
    private List<String> months;

    /** OVERALL, OP, IP — each with three metric rows. */
    private List<MonthWiseDenialMatrixSectionDTO> sections;
}
