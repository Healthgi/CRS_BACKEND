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
public class PayerBusinessContributionRowDTO {

    private Integer rank;

    @JsonProperty("receiver_id")
    private String receiverId;

    @JsonProperty("receiver_name")
    private String receiverName;

    @JsonProperty("claimed_amount")
    private BigDecimal claimedAmount;

    @JsonProperty("business_contribution_percentage")
    private BigDecimal businessContributionPercentage;
}
