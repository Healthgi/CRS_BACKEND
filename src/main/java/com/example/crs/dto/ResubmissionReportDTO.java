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
public class ResubmissionReportDTO {

    private Integer year;
    private String searchOn;
    private List<Long> officeIds;
    private List<ResubmissionMonthDTO> months;
}
