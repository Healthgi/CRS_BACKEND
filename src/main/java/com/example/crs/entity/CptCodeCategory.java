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
@Table(name = "cpt_code_categories")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CptCodeCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "table_id")
    private Long tableId;

    @Column(name = "cpt_code", length = 50, nullable = false, unique = true)
    private String cptCode;

    @Column(name = "cpt_category", length = 255, nullable = false)
    private String cptCategory;
}
