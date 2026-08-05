package com.example.crs.dto;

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
public class FinancialRiskOverviewDTO {

    private Integer year;

    @JsonProperty("search_on")
    private String searchOn;

    @JsonProperty("office_id")
    private List<Long> officeIds;

    /** Monthly write-off amounts for charting. */
    @JsonProperty("writeoff_by_month")
    private List<FinancialRiskMonthPointDTO> writeoffByMonth;

    /** Medical / Technical / Administrative / Total write-off breakdown. */
    @JsonProperty("writeoff_by_category")
    private List<WriteoffCategoryDTO> writeoffByCategory;

    /** Unprocessed amount trend — outstanding by month. */
    @JsonProperty("unprocessed_trend")
    private List<FinancialRiskMonthPointDTO> unprocessedTrend;

    /** Settled (paid) vs pending (unprocessed) by settlement month. */
    @JsonProperty("settlement_tracking")
    private List<FinancialRiskSettlementPointDTO> settlementTracking;
}
