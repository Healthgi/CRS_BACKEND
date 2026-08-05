package com.example.crs.dto;

import java.math.BigDecimal;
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
public class MonthWiseDenialMatrixRowDTO {

    /** Display label, e.g. "Initial Rejection %", "OP Current Rejection Value ('000)". */
    private String metric;

    /** Jan–Dec values (12 entries). Percentages to 1 decimal; values in thousands as integers. */
    private List<BigDecimal> values;

    @JsonProperty("fy_total")
    private BigDecimal fyTotal;
}
