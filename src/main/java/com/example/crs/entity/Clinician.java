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
@Table(name = "clinicians")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Clinician {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "clinician_id")
    private Long clinicianId;
    
    @Column(name = "clinicianno", length = 50)
    private String clinicianno;
    
    @Column(name = "clinician_name", length = 100)
    private String clinicianName;
    
    @Column(name = "doctor_name_as_per_heartbeat", length = 100)
    private String doctorNameAsPerHeartbeat;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;
}

