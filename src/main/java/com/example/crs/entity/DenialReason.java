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
@Table(name = "denial_reasons")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DenialReason {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "denial_code", length = 50, nullable = false)
    private String denialCode;

    @Column(name = "denial_reasons", length = 2000, nullable = false)
    private String denialReasons;
}
