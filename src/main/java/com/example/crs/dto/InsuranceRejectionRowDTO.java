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
public class InsuranceRejectionRowDTO {

    /** Month label (Jan–Dec), patient type (IP/OP), or "Total". */
    private String label;

    /** 1–12 for months; null for totals / IP / OP. */
    private Integer month;

    @JsonProperty("claimed_amount")
    private BigDecimal claimedAmount;

    @JsonProperty("processed_amount")
    private BigDecimal processedAmount;

    @JsonProperty("paid_amount")
    private BigDecimal paidAmount;

    @JsonProperty("initial_rejected")
    private BigDecimal initialRejected;

    @JsonProperty("initial_rejected_percentage")
    private BigDecimal initialRejectedPercentage;

    @JsonProperty("current_rejected")
    private BigDecimal currentRejected;

    @JsonProperty("current_rejected_percentage")
    private BigDecimal currentRejectedPercentage;

    @JsonProperty("unprocessed")
    private BigDecimal unprocessed;

    @JsonProperty("unprocessed_percentage")
    private BigDecimal unprocessedPercentage;

    @JsonProperty("processed_percentage")
    private BigDecimal processedPercentage;
}
