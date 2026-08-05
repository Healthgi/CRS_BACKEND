package com.example.crs.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDTO {
    // Response fields (not in request)
    private Long userId;
    private LocalDate activeDate;
    private LocalDate deactiveDate;
    private Boolean activeUser;
    
    // Request fields (roleId is needed for credential creation)
    @NotBlank(message = "Employee ID is required")
    @Size(max = 50, message = "Employee ID must not exceed 50 characters")
    private String employeeId;
    
    @NotBlank(message = "Username is required")
    @Size(max = 100, message = "Username must not exceed 100 characters")
    private String username;
    
    @Size(max = 50, message = "User code must not exceed 50 characters")
    private String userCode;
    
    @Size(max = 100, message = "User label must not exceed 100 characters")
    private String userLabel;
    
    @Size(max = 50, message = "User type must not exceed 50 characters")
    private String userType;
    
    private Long officeId;
    private String officeName;
    private String officeCode;
    private Long designationId;
    private String designationName;
    private Long categoryId;
    private String categoryName;
    
    @Size(max = 100, message = "Licence must not exceed 100 characters")
    private String licence;
    
    @Size(max = 255, message = "Sign must not exceed 255 characters")
    private String sign;
    
    @Size(max = 255, message = "Stamp must not exceed 255 characters")
    private String stamp;
    
    @Size(max = 150, message = "Arabic name must not exceed 150 characters")
    private String arabicName;
    
    @Email(message = "Email should be valid")
    @Size(max = 150, message = "Email must not exceed 150 characters")
    private String email;
    
    @Size(max = 20, message = "Mobile must not exceed 20 characters")
    private String mobile;
    
    @Size(max = 100, message = "Permission must not exceed 100 characters")
    private String permission;
    
    @NotNull(message = "Role ID is required")
    private Long roleId;
    private String roleName;
}

