package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.DenialReason;

@Repository
public interface DenialReasonRepository extends JpaRepository<DenialReason, Long> {
    Optional<DenialReason> findByDenialCode(String denialCode);
    boolean existsByDenialCode(String denialCode);
}
