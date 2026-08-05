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
public class TopDenialReasonTypeOverviewDTO {

    private Integer year;
    private String searchOn;
    private List<Long> officeIds;

    @JsonProperty("total_current_rejected_amount")
    private BigDecimal totalCurrentRejectedAmount;

    @JsonProperty("denial_types")
    private List<TopDenialReasonTypeRowDTO> denialTypes;
}
