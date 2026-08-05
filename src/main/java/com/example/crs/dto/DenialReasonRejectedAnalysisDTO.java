package com.example.crs.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DenialReasonRejectedAnalysisDTO {

    @JsonProperty("denial_code")
    private String denialCode;

    /** Matches {@code denial_reasons} from GET /api/denial-reasons/by-code/{code} */
    @JsonProperty("denial_reason")
    private String denialReason;

    /** Sum of net_amount on all activities with this denial code (every rejecting row). */
    @JsonProperty("rejected_amount")
    private BigDecimal rejectedAmount;

    /** Share of sum of all rejecting rows (all codes) attributed to this code (0–100). */
    @JsonProperty("percentage")
    private BigDecimal percentage;
}
