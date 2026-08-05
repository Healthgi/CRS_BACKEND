package com.example.crs.dto;

import java.math.BigDecimal;
import java.util.List;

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
public class PayerBusinessContributionOverviewDTO {

    private Integer year;
    private String searchOn;
    private List<Long> officeIds;

    @JsonProperty("total_claimed_amount")
    private BigDecimal totalClaimedAmount;

    private List<PayerBusinessContributionRowDTO> payers;
}
