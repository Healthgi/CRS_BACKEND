package com.example.crs.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.SyncLog;

@Repository
public interface SyncLogRepository extends JpaRepository<SyncLog, Long> {
    boolean existsBySyncTypeAndSyncDatetimeBetween(String syncType, LocalDateTime from, LocalDateTime to);

    Optional<SyncLog> findTopByTableIdAndSyncTypeOrderBySyncDatetimeDesc(Long tableId, String syncType);
}
