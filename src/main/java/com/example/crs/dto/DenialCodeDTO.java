package com.example.crs.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DenialCodeDTO {
    @JsonProperty("denial_id")
    private Long denialId;
    
    @JsonProperty("denial_code")
    @NotBlank(message = "Denial code is required")
    @Size(max = 50, message = "Denial code must not exceed 50 characters")
    private String denialCode;
    
    @JsonProperty("denial_type")
    @Size(max = 100, message = "Denial type must not exceed 100 characters")
    private String denialType;

    @JsonProperty("denial_category")
    @Size(max = 100, message = "Denial category must not exceed 100 characters")
    private String denialCategory;

    @JsonProperty("category")
    @Size(max = 100, message = "Category must not exceed 100 characters")
    private String category;
}

