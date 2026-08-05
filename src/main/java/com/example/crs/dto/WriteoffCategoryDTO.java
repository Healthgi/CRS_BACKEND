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
public class WriteoffCategoryDTO {

    /** Medical, Technical, Administrative (includes Other), or Total */
    private String category;

    @JsonProperty("processed_amount")
    private BigDecimal processedAmount;

    @JsonProperty("paid_amount")
    private BigDecimal paidAmount;

    @JsonProperty("writeoff_amount")
    private BigDecimal writeoffAmount;
}
