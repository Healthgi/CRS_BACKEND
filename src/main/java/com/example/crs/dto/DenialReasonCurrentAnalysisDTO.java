package com.example.crs.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DenialReasonCurrentAnalysisDTO {

    @JsonProperty("denial_code")
    private String denialCode;

    /** Matches {@code denial_reasons} from GET /api/denial-reasons/by-code/{code} */
    @JsonProperty("denial_reason")
    private String denialReason;

    @JsonProperty("current_rejected_amount")
    private BigDecimal currentRejectedAmount;

    /** Share of total current rejected amount across all denial codes (0–100). */
    @JsonProperty("percentage")
    private BigDecimal percentage;
}
