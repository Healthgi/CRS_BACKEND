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
public class DenialReasonDTO {

    private Long id;

    @JsonProperty("denial_code")
    @NotBlank(message = "Denial code is required")
    @Size(max = 50, message = "Denial code must not exceed 50 characters")
    private String denialCode;

    @JsonProperty("denial_reasons")
    @NotBlank(message = "Denial reason is required")
    @Size(max = 2000, message = "Denial reason must not exceed 2000 characters")
    private String denialReasons;
}
