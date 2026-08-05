package com.example.crs.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.RemittanceHeader;
import java.util.Optional;

@Repository
public interface RemittanceHeaderRepository extends JpaRepository<RemittanceHeader, Long> {
    Optional<RemittanceHeader> findByTransactionId(String transactionId);
    boolean existsByTransactionId(String transactionId);
}

