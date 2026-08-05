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
public class PayerIdDTO {
    @JsonProperty("payerid")
    private Long payerid;
    
    @JsonProperty("payeridno")
    @NotBlank(message = "Payer ID number is required")
    @Size(max = 50, message = "Payer ID number must not exceed 50 characters")
    private String payeridno;
    
    @JsonProperty("payername")
    @NotBlank(message = "Payer name is required")
    @Size(max = 100, message = "Payer name must not exceed 100 characters")
    private String payername;
}

