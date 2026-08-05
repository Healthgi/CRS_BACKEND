package com.example.crs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfficeBasicDTO {
    private Long officeId;
    private String facilityId;
    private String officeName;
}
