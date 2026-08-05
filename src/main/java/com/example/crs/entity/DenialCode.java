package com.example.crs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "denial_codes")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DenialCode {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "denial_id")
    private Long denialId;
    
    @Column(name = "denial_code", length = 50, nullable = false)
    private String denialCode;
    
    @Column(name = "denial_type", length = 100)
    private String denialType;

    @Column(name = "denial_category", length = 100)
    private String denialCategory;

    @Column(name = "category", length = 100)
    private String category;
}

