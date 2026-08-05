package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.Clinician;

@Repository
public interface ClinicianRepository extends JpaRepository<Clinician, Long> {
    Optional<Clinician> findByClinicianno(String clinicianno);
}

