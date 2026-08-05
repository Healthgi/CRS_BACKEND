package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.EncounterType;

@Repository
public interface EncounterTypeRepository extends JpaRepository<EncounterType, Long> {
    Optional<EncounterType> findByEncounterType(String encounterType);
    boolean existsByEncounterType(String encounterType);
}
