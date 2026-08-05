package com.example.crs.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "claims")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Claim {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    
    @Column(name = "claim_id", length = 50)
    private String claimId;
    
    @ManyToOne
    @JoinColumn(name = "remittance_header_id", nullable = false)
    private RemittanceHeader transaction;
    
    @Column(name = "payer_id", length = 50)
    private String payerId;
    
    @Column(name = "provider_id", length = 50)
    private String providerId;
    
    @Column(name = "facility_id", length = 50)
    private String facilityId;
    
    @Column(name = "payment_reference", length = 50)
    private String paymentReference;
    
    @Column(name = "settlement_date", columnDefinition = "TEXT")
    private String settlementDate;
    
    @Column(name = "comments", columnDefinition = "TEXT")
    private String comments;
    
    @Column(name = "denial_code", length = 50)
    private String denialCode;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}

