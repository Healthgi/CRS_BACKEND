package com.example.crs.dto;

import java.math.BigDecimal;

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
public class FinancialRiskSettlementPointDTO {

    private String month;
    private String yearMonth;

    /** Paid / remitted amount for the month. */
    private BigDecimal settled;

    /** Unprocessed / outstanding amount for the month. */
    private BigDecimal pending;
}
