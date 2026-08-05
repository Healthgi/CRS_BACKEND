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
public class CptCodeCategoryDTO {

    @JsonProperty("table_id")
    private Long tableId;

    @JsonProperty("cpt_code")
    @NotBlank(message = "CPT code is required")
    @Size(max = 50, message = "CPT code must not exceed 50 characters")
    private String cptCode;

    @JsonProperty("cpt_category")
    @NotBlank(message = "CPT category is required")
    @Size(max = 255, message = "CPT category must not exceed 255 characters")
    private String cptCategory;
}
