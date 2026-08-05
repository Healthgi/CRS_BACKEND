package com.example.crs.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.SyncDTO;
import com.example.crs.entity.Sync;
import com.example.crs.entity.SyncLog;
import com.example.crs.repository.SyncLogRepository;
import com.example.crs.repository.SyncRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class SyncService {

    private static final String PIPELINE_SYNC_TYPE = "PIPELINE_DAILY_RUN";
    private static final DateTimeFormatter SYNC_TIME_FORMAT = DateTimeFormatter.ofPattern("hh:mma", Locale.ENGLISH);

    private final SyncRepository syncRepository;
    private final SyncLogRepository syncLogRepository;

    public SyncDTO create(SyncDTO dto) {
        long startNs = System.nanoTime();

        Sync sync = new Sync();
        sync.setSyncTime(dto.getSyncTime());
        Sync saved = syncRepository.save(sync);

        saveLog(
                saved.getTableId(),
                "INSERT",
                System.nanoTime() - startNs);

        return toDto(saved);
    }

    public SyncDTO update(Long tableId, SyncDTO dto) {
        long startNs = System.nanoTime();

        Sync sync = syncRepository.findById(tableId)
                .orElseThrow(() -> new IllegalArgumentException("Sync not found with table_id: " + tableId));
        sync.setSyncTime(dto.getSyncTime());
        Sync saved = syncRepository.save(sync);

        saveLog(saved.getTableId(), "UPDATE", System.nanoTime() - startNs);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public Optional<SyncDTO> getLatest() {
        return syncRepository.findTopByOrderByTableIdDesc().map(sync -> {
            SyncDTO dto = toDto(sync);
            syncLogRepository
                    .findTopByTableIdAndSyncTypeOrderBySyncDatetimeDesc(sync.getTableId(), PIPELINE_SYNC_TYPE)
                    .ifPresent(log -> {
                        LocalDateTime ranAt = log.getSyncDatetime();
                        dto.setSyncDate(ranAt.toLocalDate());
                        dto.setLastSyncTime(ranAt.format(SYNC_TIME_FORMAT).toUpperCase(Locale.ENGLISH));
                    });
            return dto;
        });
    }

    private void saveLog(Long tableId, String type, long elapsedNs) {
        SyncLog log = new SyncLog();
        log.setTableId(tableId);
        log.setSyncType(type);
        log.setSyncDatetime(LocalDateTime.now());
        log.setExecutionTimeMs(elapsedNs / 1_000_000);
        syncLogRepository.save(log);
    }

    private SyncDTO toDto(Sync entity) {
        SyncDTO dto = new SyncDTO();
        dto.setTableId(entity.getTableId());
        dto.setSyncTime(entity.getSyncTime());
        return dto;
    }
}
