package com.example.crs.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DesignationDTO {
    private Long designationId;
    
    @Size(max = 100, message = "Designation name must not exceed 100 characters")
    private String designationName;
}

