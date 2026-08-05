package com.example.crs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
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
@Table(name = "transactions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "transaction_id")
    private Long transactionId;
    
    @Column(name = "file_id", length = 100)
    private String fileId;
    
    @Column(name = "file_name", length = 255)
    private String fileName;
    
    @Column(name = "sender_id", length = 100)
    private String senderId;
    
    @Column(name = "receiver_id", length = 100)
    private String receiverId;
    
    @Column(name = "transaction_date", columnDefinition = "TEXT")
    private String transactionDate;
    
    @Column(name = "record_count")
    private Integer recordCount;
    
    @Column(name = "is_downloaded")
    private Boolean isDownloaded = false;
    
    @Column(name = "is_extracted")
    private Integer isExtracted = 0;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "office_id", nullable = false)
    private Office office;
}

