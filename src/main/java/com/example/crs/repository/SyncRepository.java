package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.Sync;

@Repository
public interface SyncRepository extends JpaRepository<Sync, Long> {
    Optional<Sync> findTopByOrderByTableIdDesc();
}
