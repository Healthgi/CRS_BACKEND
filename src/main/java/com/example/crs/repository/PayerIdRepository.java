package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.PayerId;

@Repository
public interface PayerIdRepository extends JpaRepository<PayerId, Long> {
    Optional<PayerId> findByPayeridno(String payeridno);
    boolean existsByPayeridno(String payeridno);
}

