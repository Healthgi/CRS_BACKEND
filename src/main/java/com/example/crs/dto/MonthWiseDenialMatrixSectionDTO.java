package com.example.crs.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthWiseDenialMatrixSectionDTO {

    /** OVERALL | OP | IP */
    private String section;

    /** Initial Rejection %, Current Rejection %, Current Rejection Value ('000). */
    private List<MonthWiseDenialMatrixRowDTO> rows;
}
