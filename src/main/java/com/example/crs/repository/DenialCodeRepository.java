package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.DenialCode;

@Repository
public interface DenialCodeRepository extends JpaRepository<DenialCode, Long> {
    Optional<DenialCode> findByDenialCode(String denialCode);
    boolean existsByDenialCode(String denialCode);
}

