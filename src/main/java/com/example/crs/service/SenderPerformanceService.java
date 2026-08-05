package com.example.crs.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.SenderPerformanceDTO;
import com.example.crs.entity.ClaimActivity;
import com.example.crs.entity.Sender;
import com.example.crs.repository.ClaimActivityRepository;
import com.example.crs.repository.SenderRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class SenderPerformanceService {

    private final ClaimActivityRepository claimActivityRepository;
    private final SenderRepository senderRepository;

    // Mirrors the hardcoded medical/technical denial sets used in DashboardService#calculateContribution
    private static final Set<String> MEDICAL_DENIAL_CODES = Set.of(
            "MNEC-003", "MNEC-004", "MNEC-005", "MNEC-006", "MNEC-007",
            "NCOV-001", "NCOV-002", "NCOV-003",
            "PRCE-001", "PRCE-002", "PRCE-003", "PRCE-006", "PRCE-007", "PRCE-010", "PRCE-011",
            "DRG-005",
            "SURC-001"
    );

    private static final Set<String> TECHNICAL_DENIAL_CODES = Set.of(
            "DUPL-001", "DUPL-002",
            "CLAI-012", "CLAI-017", "CLAI-008", "CLAI-014", "CLAI-018",
            "TIME-001", "TIME-002", "TIME-003",
            "AUTH-001", "AUTH-002", "AUTH-003", "AUTH-004", "AUTH-005", "AUTH-007", "AUTH-010", "AUTH-011",
            "ELIG-001", "ELIG-005", "ELIG-006", "ELIG-007", "ELIG-008",
            "CODE-001", "CODE-006", "CODE-010", "CODE-012", "CODE-013", "CODE-014",
            "COPY-001", "COPY-002",
            "BENX-002", "BENX-005"
    );

    @Transactional(readOnly = true)
    public List<SenderPerformanceDTO> getSenderPerformance() {
        List<ClaimActivity> allActivities = claimActivityRepository.findAll();
        return buildSenderPerformance(allActivities);
    }

    @Transactional(readOnly = true)
    public List<SenderPerformanceDTO> getSenderPerformanceByOffice(Long officeId) {
        List<ClaimActivity> officeActivities = claimActivityRepository.findByOfficeId(officeId);
        return buildSenderPerformance(officeActivities);
    }

    @Transactional(readOnly = true)
    public SenderPerformanceDTO getSenderPerformanceBySenderIdAndOffice(String senderId, Long officeId) {
        if (senderId == null || senderId.isBlank()) {
            throw new IllegalArgumentException("senderId is required");
        }

        List<ClaimActivity> officeActivities = claimActivityRepository.findByOfficeId(officeId);
        if (officeActivities == null || officeActivities.isEmpty()) {
            throw new IllegalArgumentException("No sender performance data available for officeId: " + officeId);
        }

        List<ClaimActivity> senderActivities = officeActivities.stream()
                .filter(a -> senderId.equals(extractSenderId(a)))
                .collect(Collectors.toList());

        if (senderActivities.isEmpty()) {
            throw new IllegalArgumentException("No data found for senderId: " + senderId + " in officeId: " + officeId);
        }

        return computeSenderPerformance(senderId, senderActivities);
    }

    private List<SenderPerformanceDTO> buildSenderPerformance(List<ClaimActivity> allActivities) {
        if (allActivities == null || allActivities.isEmpty()) {
            return List.of();
        }

        Map<String, List<ClaimActivity>> bySenderId = groupBySenderId(allActivities);
        if (bySenderId.isEmpty()) {
            return List.of();
        }

        List<SenderPerformanceDTO> result = new ArrayList<>();
        for (Map.Entry<String, List<ClaimActivity>> entry : bySenderId.entrySet()) {
            result.add(computeSenderPerformance(entry.getKey(), entry.getValue()));
        }

        result.sort(Comparator.comparing(SenderPerformanceDTO::getSenderId, Comparator.nullsLast(String::compareTo)));
        return result;
    }

    @Transactional(readOnly = true)
    public SenderPerformanceDTO getSenderPerformanceBySenderId(String senderId) {
        if (senderId == null || senderId.isBlank()) {
            throw new IllegalArgumentException("senderId is required");
        }

        List<ClaimActivity> allActivities = claimActivityRepository.findAll();
        if (allActivities == null || allActivities.isEmpty()) {
            throw new IllegalArgumentException("No sender performance data available");
        }

        List<ClaimActivity> senderActivities = allActivities.stream()
                .filter(a -> senderId.equals(extractSenderId(a)))
                .collect(Collectors.toList());

        if (senderActivities.isEmpty()) {
            throw new IllegalArgumentException("No data found for senderId: " + senderId);
        }

        return computeSenderPerformance(senderId, senderActivities);
    }

    private Map<String, List<ClaimActivity>> groupBySenderId(List<ClaimActivity> allActivities) {
        Map<String, List<ClaimActivity>> bySenderId = new HashMap<>();

        for (ClaimActivity activity : allActivities) {
            String senderId = extractSenderId(activity);
            if (senderId == null || senderId.isEmpty()) {
                continue; // senderId comes from remittance_header.sender_id
            }
            bySenderId.computeIfAbsent(senderId, k -> new ArrayList<>()).add(activity);
        }

        return bySenderId;
    }

    private SenderPerformanceDTO computeSenderPerformance(String senderId, List<ClaimActivity> activities) {
        BigDecimal claimedAmount = activities.stream()
                .map(ClaimActivity::getNetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal processedAmount = activities.stream()
                .filter(activity -> {
                    BigDecimal payment = activity.getPaymentAmount();
                    String denialCode = activity.getDenialCode();
                    boolean hasPayment = payment != null && payment.compareTo(BigDecimal.ZERO) > 0;
                    boolean hasDenialCode = denialCode != null && !denialCode.isEmpty();
                    return hasPayment || hasDenialCode;
                })
                .map(ClaimActivity::getNetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal unprocessedAmount = claimedAmount.subtract(processedAmount);

        Map<String, ClaimActivity> firstRejectedByClaim = new HashMap<>();
        Map<String, ClaimActivity> latestRejectedByClaim = new HashMap<>();

        for (ClaimActivity activity : activities) {
            String denialCode = activity.getDenialCode();
            if (denialCode == null || denialCode.isEmpty()) {
                continue;
            }
            if (activity.getClaim() == null || activity.getClaim().getClaimId() == null) {
                continue;
            }

            String claimId = activity.getClaim().getClaimId();
            LocalDateTime createdAt = activity.getCreatedAt();

            // initial rejected = first rejected row per claim_id (by created_at)
            ClaimActivity existingFirst = firstRejectedByClaim.get(claimId);
            if (existingFirst == null) {
                firstRejectedByClaim.put(claimId, activity);
            } else {
                LocalDateTime existingTime = existingFirst.getCreatedAt();
                if ((createdAt != null && existingTime == null)
                        || (createdAt != null && existingTime != null && createdAt.isBefore(existingTime))) {
                    firstRejectedByClaim.put(claimId, activity);
                }
            }

            // current rejected = latest rejected row per claim_id (by created_at)
            ClaimActivity existingLatest = latestRejectedByClaim.get(claimId);
            if (existingLatest == null) {
                latestRejectedByClaim.put(claimId, activity);
            } else {
                LocalDateTime existingTime = existingLatest.getCreatedAt();
                if ((createdAt != null && existingTime == null)
                        || (createdAt != null && existingTime != null && createdAt.isAfter(existingTime))) {
                    latestRejectedByClaim.put(claimId, activity);
                }
            }
        }

        BigDecimal initialRejectedAmount = firstRejectedByClaim.values().stream()
                .map(ClaimActivity::getNetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal currentRejectedAmount = latestRejectedByClaim.values().stream()
                .map(ClaimActivity::getNetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal initialRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            initialRejectedPercentage = initialRejectedAmount
                    .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"));
        }

        BigDecimal currentRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            currentRejectedPercentage = currentRejectedAmount
                    .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"));
        }

        BigDecimal contribution = calculateContribution(activities);

        Sender senderMeta = senderRepository.findBySenderId(senderId).orElse(null);
        String senderName = senderMeta != null ? senderMeta.getSenderName() : null;

        return new SenderPerformanceDTO(
                senderId,
                senderName,
                claimedAmount,
                processedAmount,
                unprocessedAmount,
                initialRejectedAmount,
                initialRejectedPercentage,
                currentRejectedAmount,
                currentRejectedPercentage,
                contribution
        );
    }

    private BigDecimal calculateContribution(List<ClaimActivity> activities) {
        Map<String, List<ClaimActivity>> activitiesByClaimId = new HashMap<>();

        for (ClaimActivity activity : activities) {
            if (activity.getDenialCode() == null || activity.getDenialCode().isEmpty() || activity.getClaim() == null) {
                continue;
            }

            String denialCode = activity.getDenialCode();
            if (!MEDICAL_DENIAL_CODES.contains(denialCode) && !TECHNICAL_DENIAL_CODES.contains(denialCode)) {
                continue;
            }

            String claimId = activity.getClaim().getClaimId();
            if (claimId == null) {
                continue;
            }
            activitiesByClaimId.computeIfAbsent(claimId, k -> new ArrayList<>()).add(activity);
        }

        BigDecimal totalContribution = BigDecimal.ZERO;

        for (Map.Entry<String, List<ClaimActivity>> entry : activitiesByClaimId.entrySet()) {
            List<ClaimActivity> claimActivities = entry.getValue();
            if (claimActivities == null || claimActivities.isEmpty()) {
                continue;
            }

            Set<Long> distinctClaimIds = claimActivities.stream()
                    .map(a -> a.getClaim() != null ? a.getClaim().getId() : null)
                    .filter(id -> id != null)
                    .collect(Collectors.toSet());

            // If claim_id has only one record in claims table, skip it
            if (distinctClaimIds.size() <= 1) {
                continue;
            }

            claimActivities.sort(Comparator.comparing(
                    ClaimActivity::getCreatedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())
            ));

            ClaimActivity firstActivity = claimActivities.get(0);
            ClaimActivity lastActivity = claimActivities.get(claimActivities.size() - 1);

            BigDecimal initialRejection = firstActivity.getNetAmount() != null ? firstActivity.getNetAmount() : BigDecimal.ZERO;
            BigDecimal currentRejection = lastActivity.getNetAmount() != null ? lastActivity.getNetAmount() : BigDecimal.ZERO;

            totalContribution = totalContribution.add(initialRejection.subtract(currentRejection));
        }

        return totalContribution;
    }

    private String extractSenderId(ClaimActivity activity) {
        if (activity == null || activity.getClaim() == null || activity.getClaim().getTransaction() == null) {
            return null;
        }
        return activity.getClaim().getTransaction().getSenderId();
    }
}

