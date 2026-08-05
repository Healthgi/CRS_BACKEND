package com.example.crs.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.example.crs.dto.SyncDTO;
import com.example.crs.entity.Office;
import com.example.crs.entity.SubmissionTransaction;
import com.example.crs.entity.SyncLog;
import com.example.crs.entity.Transaction;
import com.example.crs.repository.OfficeRepository;
import com.example.crs.repository.SubmissionTransactionRepository;
import com.example.crs.repository.SyncLogRepository;
import com.example.crs.repository.TransactionRepository;

import com.example.crs.component.ReportGenerationLock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class SyncPipelineSchedulerService {

    private static final DateTimeFormatter SYNC_TIME_FORMAT = DateTimeFormatter.ofPattern("hh:mma", Locale.ENGLISH);
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final String PIPELINE_SYNC_TYPE = "PIPELINE_DAILY_RUN";
    private static final String DEFAULT_FROM_DATE = "2024-01-01";
    private static final int LOOKBACK_DAYS = 4;

    private static final DateTimeFormatter[] DATE_TIME_FORMATS = new DateTimeFormatter[] {
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy H:mm"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME
    };

    private static final DateTimeFormatter[] DATE_ONLY_FORMATS = new DateTimeFormatter[] {
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/yyyy")
    };

    private final SyncService syncService;
    private final SyncLogRepository syncLogRepository;
    private final OfficeRepository officeRepository;
    private final TransactionRepository transactionRepository;
    private final SubmissionTransactionRepository submissionTransactionRepository;
    private final TransactionService transactionService;
    private final SubmissionTransactionService submissionTransactionService;
    private final ActivityReportService activityReportService;
    private final ReportGenerationLock reportGenerationLock;

    @Value("${sync.pipeline.office-ids:}")
    private String configuredOfficeIds;

    @Scheduled(cron = "${sync.pipeline.check-cron:0 * * * * *}")
    public void runDailyPipelineIfDue() {
        if (reportGenerationLock.isRunning()) {
            log.info("Skipping sync pipeline check because activity report generation is running");
            return;
        }

        Optional<SyncDTO> latestSync = syncService.getLatest();
        if (latestSync.isEmpty() || isBlank(latestSync.get().getSyncTime())) {
            return;
        }

        LocalTime expectedTime = parseSyncTime(latestSync.get().getSyncTime());
        if (expectedTime == null) {
            log.warn("Skipping pipeline; invalid sync_time format: {}", latestSync.get().getSyncTime());
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        if (now.getHour() != expectedTime.getHour() || now.getMinute() != expectedTime.getMinute()) {
            return;
        }

        LocalDate today = now.toLocalDate();
        if (hasPipelineRunAlready(today)) {
            return;
        }

        executePipelineForToday(latestSync.get(), today);
    }

    private void executePipelineForToday(SyncDTO latestSync, LocalDate runDate) {
        List<Office> targetOffices = resolveTargetOffices();
        if (targetOffices.isEmpty()) {
            log.warn("Pipeline skipped; no eligible offices found.");
            return;
        }

        log.info("Pipeline started for {} offices at sync_time={}", targetOffices.size(), latestSync.getSyncTime());

        for (Office office : targetOffices) {
            Long officeId = office.getOfficeId();
            if (officeId == null) {
                continue;
            }

            try {
                String remittanceFromDate = calculateRemittanceFromDate(officeId);
                runStepWithLog(
                        latestSync.getTableId(),
                        "REM_FETCH_OFFICE_" + officeId,
                        () -> transactionService.fetchAndSaveTransactions(officeId, remittanceFromDate, null));
                runStepWithLog(
                        latestSync.getTableId(),
                        "REM_EXTRACT_OFFICE_" + officeId,
                        () -> transactionService.processRemittanceExtraction(officeId));

                String submissionFromDate = calculateSubmissionFromDate(officeId);
                runStepWithLog(
                        latestSync.getTableId(),
                        "SUB_FETCH_OFFICE_" + officeId,
                        () -> submissionTransactionService.fetchForOffice(officeId, submissionFromDate, null));
                runStepWithLog(
                        latestSync.getTableId(),
                        "SUB_EXTRACT_OFFICE_" + officeId,
                        () -> submissionTransactionService.extractSubmissionByOffice(officeId));
            } catch (Exception ex) {
                log.error("Pipeline failed for office {}: {}", officeId, ex.getMessage(), ex);
            }
        }

        runStepWithLog(
                latestSync.getTableId(),
                "ACTIVITY_REPORT_GENERATE",
                activityReportService::regenerateActivityReport);
        savePipelineRunLog(latestSync.getTableId(), runDate);
        log.info("Pipeline completed successfully for date {}", runDate);
    }

    private List<Office> resolveTargetOffices() {
        List<Office> allOffices = officeRepository.findAll();
        if (isBlank(configuredOfficeIds)) {
            return allOffices.stream()
                    .filter(this::hasCredentials)
                    .toList();
        }

        Set<Long> allowedOfficeIds = parseOfficeIds(configuredOfficeIds);
        return allOffices.stream()
                .filter(this::hasCredentials)
                .filter(office -> office.getOfficeId() != null && allowedOfficeIds.contains(office.getOfficeId()))
                .sorted(Comparator.comparing(Office::getOfficeId))
                .toList();
    }

    private String calculateRemittanceFromDate(Long officeId) {
        List<Transaction> officeTransactions = transactionRepository.findByOfficeOfficeId(officeId);
        if (officeTransactions.isEmpty()) {
            return DEFAULT_FROM_DATE;
        }

        Optional<LocalDate> latestDate = officeTransactions.stream()
                .map(Transaction::getTransactionDate)
                .map(this::parseToLocalDate)
                .flatMap(Optional::stream)
                .max(LocalDate::compareTo);

        return latestDate
                .map(date -> date.minusDays(LOOKBACK_DAYS).format(ISO_DATE))
                .orElse(DEFAULT_FROM_DATE);
    }

    private String calculateSubmissionFromDate(Long officeId) {
        List<SubmissionTransaction> officeTransactions = submissionTransactionRepository.findByOfficeOfficeId(officeId);

        if (officeTransactions.isEmpty()) {
            return DEFAULT_FROM_DATE;
        }

        Optional<LocalDate> latestDate = officeTransactions.stream()
                .map(SubmissionTransaction::getTransactionDate)
                .map(this::parseToLocalDate)
                .flatMap(Optional::stream)
                .max(LocalDate::compareTo);

        return latestDate
                .map(date -> date.minusDays(LOOKBACK_DAYS).format(ISO_DATE))
                .orElse(DEFAULT_FROM_DATE);
    }

    private Optional<LocalDate> parseToLocalDate(String rawDate) {
        if (isBlank(rawDate)) {
            return Optional.empty();
        }
        String value = rawDate.trim();

        for (DateTimeFormatter formatter : DATE_TIME_FORMATS) {
            try {
                return Optional.of(LocalDateTime.parse(value, formatter).toLocalDate());
            } catch (DateTimeParseException ignored) {
            }
        }

        for (DateTimeFormatter formatter : DATE_ONLY_FORMATS) {
            try {
                return Optional.of(LocalDate.parse(value, formatter));
            } catch (DateTimeParseException ignored) {
            }
        }

        return Optional.empty();
    }

    private boolean hasPipelineRunAlready(LocalDate runDate) {
        LocalDateTime from = runDate.atStartOfDay();
        LocalDateTime to = runDate.plusDays(1).atStartOfDay();
        return syncLogRepository.existsBySyncTypeAndSyncDatetimeBetween(PIPELINE_SYNC_TYPE, from, to);
    }

    private void savePipelineRunLog(Long tableId, LocalDate runDate) {
        SyncLog logEntry = new SyncLog();
        logEntry.setTableId(tableId != null ? tableId : 0L);
        logEntry.setSyncType(PIPELINE_SYNC_TYPE);
        logEntry.setSyncDatetime(runDate.atTime(LocalTime.now()));
        logEntry.setExecutionTimeMs(0L);
        syncLogRepository.save(logEntry);
    }

    private void runStepWithLog(Long tableId, String syncType, StepAction action) {
        LocalDateTime startedAt = LocalDateTime.now();
        long startNs = System.nanoTime();
        try {
            action.run();
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            saveStepLog(tableId, syncType, startedAt, elapsedMs);
        } catch (Exception ex) {
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            saveStepLog(tableId, syncType + "_FAILED", startedAt, elapsedMs);
            throw ex;
        }
    }

    private void saveStepLog(Long tableId, String syncType, LocalDateTime startedAt, long elapsedMs) {
        SyncLog logEntry = new SyncLog();
        logEntry.setTableId(tableId != null ? tableId : 0L);
        logEntry.setSyncType(syncType);
        logEntry.setSyncDatetime(startedAt);
        logEntry.setExecutionTimeMs(elapsedMs);
        syncLogRepository.save(logEntry);
    }

    private Set<Long> parseOfficeIds(String rawOfficeIds) {
        Set<Long> ids = new LinkedHashSet<>();
        String[] tokens = rawOfficeIds.split(",");
        for (String token : tokens) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ids.add(Long.parseLong(trimmed));
            } catch (NumberFormatException ignored) {
                log.warn("Ignoring invalid office id in sync.pipeline.office-ids: {}", trimmed);
            }
        }
        return ids;
    }

    private LocalTime parseSyncTime(String value) {
        try {
            return LocalTime.parse(value.trim().toUpperCase(Locale.ENGLISH), SYNC_TIME_FORMAT);
        } catch (Exception ex) {
            return null;
        }
    }

    private boolean hasCredentials(Office office) {
        return office != null
                && !isBlank(office.getDhpId())
                && !isBlank(office.getDhpPassword());
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @FunctionalInterface
    private interface StepAction {
        void run();
    }
}
