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
@Table(name = "payer_ids")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PayerId {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payerid")
    private Long payerid;
    
    @Column(name = "payeridno", length = 50, nullable = false)
    private String payeridno;
    
    @Column(name = "payername", length = 100, nullable = false)
    private String payername;
}

