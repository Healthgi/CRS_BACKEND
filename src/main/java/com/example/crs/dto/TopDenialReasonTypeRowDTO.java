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
public class TopDenialReasonTypeRowDTO {

    private Integer rank;

    @JsonProperty("denial_type")
    private String denialType;

    @JsonProperty("denial_category")
    private String denialCategory;

    @JsonProperty("category")
    private String category;

    @JsonProperty("current_rejected_amount")
    private BigDecimal currentRejectedAmount;

    @JsonProperty("percentage")
    private BigDecimal percentage;
}
