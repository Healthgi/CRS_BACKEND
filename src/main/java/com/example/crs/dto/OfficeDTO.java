package com.example.crs.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfficeDTO {
    private Long officeId;

    @Size(max = 100, message = "Office name must not exceed 100 characters")
    private String officeName;

    @Size(max = 50, message = "Office code must not exceed 50 characters")
    private String officeCode;

    @Size(max = 100, message = "Prefix must not exceed 100 characters")
    private String prefix;

    @Size(max = 250, message = "Address line 1 must not exceed 250 characters")
    private String address1;

    @Size(max = 250, message = "Address line 2 must not exceed 250 characters")
    private String address2;

    @Size(max = 250, message = "Address line 3 must not exceed 250 characters")
    private String address3;

    @Size(max = 50, message = "Office telephone must not exceed 50 characters")
    private String officeTele;

    @Size(max = 50, message = "Office mobile must not exceed 50 characters")
    private String officeMobile;

    @Size(max = 50, message = "Pincode must not exceed 50 characters")
    private String pincode;

    @Size(max = 50, message = "TRN must not exceed 50 characters")
    private String trn;

    @Size(max = 50, message = "Facility ID must not exceed 50 characters")
    private String facilityId;

    @Size(max = 100, message = "DHP ID must not exceed 100 characters")
    private String dhpId;

    @Size(max = 255, message = "DHP Password must not exceed 255 characters")
    private String dhpPassword;
}
