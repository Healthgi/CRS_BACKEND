package com.example.crs.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UnprocessedMonthDTO {

    private String month;
    private String yearMonth;

    @JsonProperty("claimed_amount")
    private BigDecimal claimedAmount;

    @JsonProperty("processed_amount")
    private BigDecimal processedAmount;

    @JsonProperty("unprocessed_amount")
    private BigDecimal unprocessedAmount;
}
