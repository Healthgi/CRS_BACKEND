package com.example.crs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;
    
    @Column(name = "employee_id", unique = true, nullable = false, length = 50)
    private String employeeId;
    
    @Column(name = "username", nullable = false, length = 100)
    private String username;
    
    @Column(name = "active_date")
    private LocalDate activeDate;
    
    @Column(name = "deactive_date")
    private LocalDate deactiveDate;
    
    @Column(name = "active_user")
    private Boolean activeUser = true;
    
    @Column(name = "user_code", length = 50)
    private String userCode;
    
    @Column(name = "user_label", length = 100)
    private String userLabel;
    
    @Column(name = "user_type", length = 50)
    private String userType;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "office_id")
    private Office office;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "designation_id")
    private Designation designation;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;
    
    @Column(name = "licence", length = 100)
    private String licence;
    
    @Column(name = "sign", length = 255)
    private String sign;
    
    @Column(name = "stamp", length = 255)
    private String stamp;
    
    @Column(name = "arabic_name", length = 150)
    private String arabicName;
    
    @Column(name = "email", length = 150)
    private String email;
    
    @Column(name = "mobile", length = 20)
    private String mobile;
    
    @Column(name = "permission", length = 100)
    private String permission;
    
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "credential_id", unique = true)
    private Credential credential;
    
    @Column(name = "created_by")
    private Long createdBy;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}

