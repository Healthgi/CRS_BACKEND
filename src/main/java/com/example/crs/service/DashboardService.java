package com.example.crs.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import com.example.crs.dto.DashboardDTO;
import com.example.crs.dto.IPOPDashboardDTO;
import com.example.crs.dto.UnprocessedMonthDTO;
import com.example.crs.dto.WriteoffCategoryDTO;
import com.example.crs.dto.WriteoffMonthDTO;
import com.example.crs.entity.Claim;
import com.example.crs.entity.ClaimActivity;
import com.example.crs.entity.DenialCode;
import com.example.crs.repository.ClaimActivityRepository;
import com.example.crs.repository.DenialCodeRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private static final List<String> WRITEOFF_CATEGORY_ORDER = List.of(
        // "Other" is intentionally merged into Administrative for this endpoint.
        "Medical", "Technical", "Administrative"
    );
    
    private final ClaimActivityRepository claimActivityRepository;
    private final DenialCodeRepository denialCodeRepository;
    
    @PersistenceContext
    private EntityManager entityManager;
    
    private static final DateTimeFormatter[] DATE_FORMATTERS = {
        DateTimeFormatter.ISO_LOCAL_DATE_TIME,
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy")
    };
    
    /**
     * Get dashboard metrics filtered by activity start date (Service month reports) - month-wise
     * Returns all months with data automatically
     */
    @Cacheable(cacheNames = "serviceMonthDashboard")
    public List<DashboardDTO> getServiceMonthDashboard() {
        try {
            return calculateDashboardMetricsByMonth("activity_start", null, null, null);
        } catch (Exception e) {
            log.error("Error in getServiceMonthDashboard: {}", e.getMessage(), e);
            return new ArrayList<>(); // Return empty list instead of throwing
        }
    }
    
    /**
     * Get dashboard metrics filtered by settlement date (Payment reports) - month-wise
     * Returns all months with data automatically
     */
    @Cacheable(cacheNames = "paymentDashboard")
    public List<DashboardDTO> getPaymentDashboard() {
        try {
            return calculateDashboardMetricsByMonth("settlement_date", null, null, null);
        } catch (Exception e) {
            log.error("Error in getPaymentDashboard: {}", e.getMessage(), e);
            return new ArrayList<>(); // Return empty list instead of throwing
        }
    }
    
    /**
     * Get dashboard metrics filtered by activity start date (Service month reports) for a specific office
     * Returns all months with data automatically for the given office
     */
    @Cacheable(cacheNames = "serviceMonthDashboardByOffice", key = "#officeId")
    public List<DashboardDTO> getServiceMonthDashboardByOffice(Long officeId) {
        try {
            return calculateDashboardMetricsByMonth("activity_start", null, null, officeId);
        } catch (Exception e) {
            log.error("Error in getServiceMonthDashboardByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get dashboard metrics filtered by settlement date (Payment reports) for a specific office
     * Returns all months with data automatically for the given office
     */
    @Cacheable(cacheNames = "paymentDashboardByOffice", key = "#officeId")
    public List<DashboardDTO> getPaymentDashboardByOffice(Long officeId) {
        try {
            return calculateDashboardMetricsByMonth("settlement_date", null, null, officeId);
        } catch (Exception e) {
            log.error("Error in getPaymentDashboardByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Write-off by settlement month: Processed Amount − Paid Amount, using only the latest claim row
     * (max internal {@code claims.id}) per business {@code claim_id}.
     */
    @Cacheable(cacheNames = "writeoffMonthSettlement")
    public List<WriteoffMonthDTO> getWriteoffMonthBySettlement() {
        try {
            return calculateWriteoffMonthBySettlement(null);
        } catch (Exception e) {
            log.error("Error in getWriteoffMonthBySettlement: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    @Cacheable(cacheNames = "writeoffMonthSettlementByOffice", key = "#officeId")
    public List<WriteoffMonthDTO> getWriteoffMonthBySettlementByOffice(Long officeId) {
        try {
            return calculateWriteoffMonthBySettlement(officeId);
        } catch (Exception e) {
            log.error("Error in getWriteoffMonthBySettlementByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Unprocessed amount by settlement month: Σ net (claimed) − Σ net on processed lines, using only activities
     * on the latest {@code claims.id} per business {@code claim_id}.
     */
    @Cacheable(cacheNames = "unprocessedMonthSettlement")
    public List<UnprocessedMonthDTO> getUnprocessedAmountMonthBySettlement() {
        try {
            return calculateUnprocessedMonthBySettlement(null);
        } catch (Exception e) {
            log.error("Error in getUnprocessedAmountMonthBySettlement: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    @Cacheable(cacheNames = "unprocessedMonthSettlementByOffice", key = "#officeId")
    public List<UnprocessedMonthDTO> getUnprocessedAmountMonthBySettlementByOffice(Long officeId) {
        try {
            return calculateUnprocessedMonthBySettlement(officeId);
        } catch (Exception e) {
            log.error("Error in getUnprocessedAmountMonthBySettlementByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * Full write-off (not month-wise) by denial category: Medical, Technical, Administrative.
     * "Administrative" includes any "Other" classification.
     * Latest claim row only per business {@code claim_id}. Per processed line: category from {@code denial_codes}
     * (same normalization as clinician summaries), with medical/technical code-set fallback when missing in DB.
     * Lines with payment but no denial map to Administrative. Write-off = Σ(net − payment) over processed lines (= processed − paid).
     */
    @Cacheable(cacheNames = "writeoffByCategory")
    public List<WriteoffCategoryDTO> getWriteoffByCategory() {
        try {
            return calculateWriteoffByCategory(null);
        } catch (Exception e) {
            log.error("Error in getWriteoffByCategory: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    @Cacheable(cacheNames = "writeoffByCategoryByOffice", key = "#officeId")
    public List<WriteoffCategoryDTO> getWriteoffByCategoryByOffice(Long officeId) {
        try {
            return calculateWriteoffByCategory(officeId);
        } catch (Exception e) {
            log.error("Error in getWriteoffByCategoryByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get IP/OP dashboard metrics - categorizes claims as IP or OP based on claim_id pattern
     * Returns metrics for both IP and OP categories
     */
    @Cacheable(cacheNames = "ipOpDashboard")
    public List<IPOPDashboardDTO> getIPOPDashboard() {
        try {
            return calculateIPOPDashboard(null);
        } catch (Exception e) {
            log.error("Error in getIPOPDashboard: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get IP/OP dashboard metrics for a specific office
     */
    @Cacheable(cacheNames = "ipOpDashboardByOffice", key = "#officeId")
    public List<IPOPDashboardDTO> getIPOPDashboardByOffice(Long officeId) {
        try {
            return calculateIPOPDashboard(officeId);
        } catch (Exception e) {
            log.error("Error in getIPOPDashboardByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get IP dashboard metrics by month - Service month reports (filtered by activity_start)
     * Returns month-wise data for IP category only, with 0 values for months without data
     */
    @Cacheable(cacheNames = "ipServiceMonthDashboard")
    public List<IPOPDashboardDTO> getIPServiceMonthDashboard() {
        try {
            return calculateIPOPDashboardByMonth("activity_start", null, "IP");
        } catch (Exception e) {
            log.error("Error in getIPServiceMonthDashboard: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get OP dashboard metrics by month - Service month reports (filtered by activity_start)
     * Returns month-wise data for OP category only, with 0 values for months without data
     */
    @Cacheable(cacheNames = "opServiceMonthDashboard")
    public List<IPOPDashboardDTO> getOPServiceMonthDashboard() {
        try {
            return calculateIPOPDashboardByMonth("activity_start", null, "OP");
        } catch (Exception e) {
            log.error("Error in getOPServiceMonthDashboard: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get IP dashboard metrics by month - Payment reports (filtered by settlement_date)
     * Returns month-wise data for IP category only, with 0 values for months without data
     */
    @Cacheable(cacheNames = "ipPaymentDashboard")
    public List<IPOPDashboardDTO> getIPPaymentDashboard() {
        try {
            return calculateIPOPDashboardByMonth("settlement_date", null, "IP");
        } catch (Exception e) {
            log.error("Error in getIPPaymentDashboard: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get OP dashboard metrics by month - Payment reports (filtered by settlement_date)
     * Returns month-wise data for OP category only, with 0 values for months without data
     */
    @Cacheable(cacheNames = "opPaymentDashboard")
    public List<IPOPDashboardDTO> getOPPaymentDashboard() {
        try {
            return calculateIPOPDashboardByMonth("settlement_date", null, "OP");
        } catch (Exception e) {
            log.error("Error in getOPPaymentDashboard: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get IP dashboard metrics by month for a specific office - Service month reports
     */
    @Cacheable(cacheNames = "ipServiceMonthDashboardByOffice", key = "#officeId")
    public List<IPOPDashboardDTO> getIPServiceMonthDashboardByOffice(Long officeId) {
        try {
            return calculateIPOPDashboardByMonth("activity_start", officeId, "IP");
        } catch (Exception e) {
            log.error("Error in getIPServiceMonthDashboardByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get OP dashboard metrics by month for a specific office - Service month reports
     */
    @Cacheable(cacheNames = "opServiceMonthDashboardByOffice", key = "#officeId")
    public List<IPOPDashboardDTO> getOPServiceMonthDashboardByOffice(Long officeId) {
        try {
            return calculateIPOPDashboardByMonth("activity_start", officeId, "OP");
        } catch (Exception e) {
            log.error("Error in getOPServiceMonthDashboardByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get IP dashboard metrics by month for a specific office - Payment reports
     */
    @Cacheable(cacheNames = "ipPaymentDashboardByOffice", key = "#officeId")
    public List<IPOPDashboardDTO> getIPPaymentDashboardByOffice(Long officeId) {
        try {
            return calculateIPOPDashboardByMonth("settlement_date", officeId, "IP");
        } catch (Exception e) {
            log.error("Error in getIPPaymentDashboardByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get OP dashboard metrics by month for a specific office - Payment reports
     */
    @Cacheable(cacheNames = "opPaymentDashboardByOffice", key = "#officeId")
    public List<IPOPDashboardDTO> getOPPaymentDashboardByOffice(Long officeId) {
        try {
            return calculateIPOPDashboardByMonth("settlement_date", officeId, "OP");
        } catch (Exception e) {
            log.error("Error in getOPPaymentDashboardByOffice: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Determine if a claim is IP or OP based on claim_id pattern
     * Rules (matching SQL logic):
     * - Extract prefix (all letters at the start)
     * - If last 2 characters of prefix are 'OI' → OP
     * - Otherwise → IP
     * - Examples: DLHI0007527 → IP, DLHO0008211 → IP, DLWOI1021394704 → OP, DLJOI9876543 → OP
     */
    private String getIPOPCategory(String claimId) {
        if (claimId == null || claimId.isEmpty()) {
            return null;
        }
        
        // Extract prefix (all letters at the start before any digits)
        StringBuilder prefix = new StringBuilder();
        for (int i = 0; i < claimId.length(); i++) {
            char c = claimId.charAt(i);
            if (Character.isLetter(c)) {
                prefix.append(Character.toUpperCase(c));
            } else {
                // Found non-letter, stop extracting prefix
                break;
            }
        }
        
        String prefixStr = prefix.toString();
        if (prefixStr.length() < 2) {
            log.debug("Claim ID {} has prefix '{}' with less than 2 characters, defaulting to IP", claimId, prefixStr);
            return "IP"; // Default to IP if prefix is too short
        }
        
        // Check if last 2 characters are 'OI'
        String lastTwo = prefixStr.substring(prefixStr.length() - 2);
        if ("OI".equals(lastTwo)) {
            log.debug("Claim ID {} categorized as OP (prefix '{}' ends with 'OI')", claimId, prefixStr);
            return "OP";
        } else {
            log.debug("Claim ID {} categorized as IP (prefix '{}' does not end with 'OI')", claimId, prefixStr);
            return "IP";
        }
    }
    
    private List<IPOPDashboardDTO> calculateIPOPDashboardByMonth(String dateField, Long officeId, String categoryFilter) {
        List<IPOPDashboardDTO> result = new ArrayList<>();
        
        try {
            // Get all activities
            List<ClaimActivity> allActivities;
            if (officeId != null) {
                allActivities = claimActivityRepository.findByOfficeId(officeId);
            } else {
                allActivities = claimActivityRepository.findAll();
            }
            
            if (allActivities == null || allActivities.isEmpty()) {
                log.warn("No activities found for officeId: {}", officeId);
                return result;
            }
            
            // Group activities by month AND by IP/OP category
            Map<String, Map<String, List<ClaimActivity>>> activitiesByMonthAndCategory = new HashMap<>();
            
            for (ClaimActivity activity : allActivities) {
                try {
                    // Get date based on dateField
                    String dateStr = null;
                    if ("activity_start".equals(dateField)) {
                        dateStr = activity.getActivityStart();
                    } else if ("settlement_date".equals(dateField)) {
                        if (activity.getClaim() != null) {
                            dateStr = activity.getClaim().getSettlementDate();
                        }
                    }
                    
                    if (dateStr == null || dateStr.isEmpty()) {
                        continue;
                    }
                    
                    // Parse date and extract year-month
                    LocalDate date = parseDateFromString(dateStr);
                    if (date == null) {
                        continue;
                    }
                    
                    String yearMonth = String.format("%04d-%02d", date.getYear(), date.getMonthValue());
                    
                    // Get IP/OP category
                    if (activity.getClaim() != null && activity.getClaim().getClaimId() != null) {
                        String category = getIPOPCategory(activity.getClaim().getClaimId());
                        if (category != null) {
                            activitiesByMonthAndCategory
                                .computeIfAbsent(yearMonth, k -> new HashMap<>())
                                .computeIfAbsent(category, k -> new ArrayList<>())
                                .add(activity);
                        }
                    }
                } catch (Exception e) {
                    log.debug("Error processing activity {}: {}", activity.getId(), e.getMessage());
                }
            }
            
            if (activitiesByMonthAndCategory.isEmpty()) {
                log.warn("No activities found with valid dates for dateField: {}", dateField);
                return result;
            }
            
            // Get all unique months (from all categories)
            Set<String> allMonths = activitiesByMonthAndCategory.keySet();
            
            // Calculate metrics for each month and category combination
            for (Map.Entry<String, Map<String, List<ClaimActivity>>> monthEntry : activitiesByMonthAndCategory.entrySet()) {
                String yearMonth = monthEntry.getKey();
                Map<String, List<ClaimActivity>> categoryMap = monthEntry.getValue();
                
                String[] parts = yearMonth.split("-");
                int month = Integer.parseInt(parts[1]);
                
                // If categoryFilter is specified, only process that category
                if (categoryFilter != null) {
                    List<ClaimActivity> categoryActivities = categoryMap.get(categoryFilter);
                    if (categoryActivities != null && !categoryActivities.isEmpty()) {
                        IPOPDashboardDTO dashboard = calculateIPOPMetrics(categoryActivities);
                        dashboard.setCategory(categoryFilter);
                        dashboard.setYearMonth(yearMonth);
                        dashboard.setMonth(getMonthAbbreviation(month));
                        result.add(dashboard);
                    } else {
                        // Month exists but no data for this category - add zero values
                        IPOPDashboardDTO dashboard = createEmptyIPOPDashboard();
                        dashboard.setCategory(categoryFilter);
                        dashboard.setYearMonth(yearMonth);
                        dashboard.setMonth(getMonthAbbreviation(month));
                        result.add(dashboard);
                    }
                } else {
                    // Process all categories
                    for (Map.Entry<String, List<ClaimActivity>> categoryEntry : categoryMap.entrySet()) {
                        String category = categoryEntry.getKey();
                        List<ClaimActivity> categoryActivities = categoryEntry.getValue();
                        
                        IPOPDashboardDTO dashboard = calculateIPOPMetrics(categoryActivities);
                        dashboard.setCategory(category);
                        dashboard.setYearMonth(yearMonth);
                        dashboard.setMonth(getMonthAbbreviation(month));
                        result.add(dashboard);
                    }
                }
            }
            
            // If categoryFilter is specified, ensure all months have an entry (even if zero)
            if (categoryFilter != null) {
                Set<String> monthsWithData = result.stream()
                    .filter(d -> d.getMonth() != null && !d.getMonth().equals("Total"))
                    .map(IPOPDashboardDTO::getYearMonth)
                    .collect(Collectors.toSet());
                
                for (String yearMonth : allMonths) {
                    if (!monthsWithData.contains(yearMonth)) {
                        String[] parts = yearMonth.split("-");
                        int month = Integer.parseInt(parts[1]);
                        IPOPDashboardDTO dashboard = createEmptyIPOPDashboard();
                        dashboard.setCategory(categoryFilter);
                        dashboard.setYearMonth(yearMonth);
                        dashboard.setMonth(getMonthAbbreviation(month));
                        result.add(dashboard);
                    }
                }
            }
            
            // Sort by year-month
            result.sort(Comparator.comparing(IPOPDashboardDTO::getYearMonth));
            
            // Add total row
            if (!result.isEmpty()) {
                List<IPOPDashboardDTO> monthlyData = result.stream()
                    .filter(d -> d.getMonth() != null && !d.getMonth().equals("Total"))
                    .collect(Collectors.toList());
                
                if (!monthlyData.isEmpty()) {
                    IPOPDashboardDTO total = calculateIPOPTotalRow(monthlyData);
                    total.setCategory(categoryFilter != null ? categoryFilter : monthlyData.get(0).getCategory());
                    total.setMonth("Total");
                    total.setYearMonth("9999-99");
                    result.add(total);
                }
            }
            
            // Re-sort to put totals at the end
            result.sort(Comparator
                .comparing((IPOPDashboardDTO d) -> d.getYearMonth() != null && d.getYearMonth().equals("9999-99") ? 1 : 0)
                .thenComparing(IPOPDashboardDTO::getYearMonth));
            
        } catch (Exception e) {
            log.error("Error in calculateIPOPDashboardByMonth: {}", e.getMessage(), e);
        }
        
        return result;
    }
    
    /**
     * Create an empty IPOPDashboardDTO with all zero values
     */
    private IPOPDashboardDTO createEmptyIPOPDashboard() {
        IPOPDashboardDTO dashboard = new IPOPDashboardDTO();
        dashboard.setClaimedAmount(BigDecimal.ZERO);
        dashboard.setProcessedAmount(BigDecimal.ZERO);
        dashboard.setPaidAmount(BigDecimal.ZERO);
        dashboard.setInitialRejectedAmount(BigDecimal.ZERO);
        dashboard.setInitialRejectedPercentage(BigDecimal.ZERO);
        dashboard.setCurrentRejectedAmount(BigDecimal.ZERO);
        dashboard.setCurrentRejectedPercentage(BigDecimal.ZERO);
        dashboard.setUnprocessedAmount(BigDecimal.ZERO);
        dashboard.setProcessedAmountPercentage(BigDecimal.ZERO);
        return dashboard;
    }
    
    private IPOPDashboardDTO calculateIPOPTotalRow(List<IPOPDashboardDTO> monthlyData) {
        IPOPDashboardDTO total = new IPOPDashboardDTO();
        
        BigDecimal totalClaimed = BigDecimal.ZERO;
        BigDecimal totalProcessed = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalInitialRejected = BigDecimal.ZERO;
        BigDecimal totalCurrentRejected = BigDecimal.ZERO;
        BigDecimal totalUnprocessed = BigDecimal.ZERO;
        
        for (IPOPDashboardDTO month : monthlyData) {
            if (month.getClaimedAmount() != null) totalClaimed = totalClaimed.add(month.getClaimedAmount());
            if (month.getProcessedAmount() != null) totalProcessed = totalProcessed.add(month.getProcessedAmount());
            if (month.getPaidAmount() != null) totalPaid = totalPaid.add(month.getPaidAmount());
            if (month.getInitialRejectedAmount() != null) totalInitialRejected = totalInitialRejected.add(month.getInitialRejectedAmount());
            if (month.getCurrentRejectedAmount() != null) totalCurrentRejected = totalCurrentRejected.add(month.getCurrentRejectedAmount());
            if (month.getUnprocessedAmount() != null) totalUnprocessed = totalUnprocessed.add(month.getUnprocessedAmount());
        }
        
        total.setClaimedAmount(totalClaimed);
        total.setProcessedAmount(totalProcessed);
        total.setPaidAmount(totalPaid);
        total.setInitialRejectedAmount(totalInitialRejected);
        total.setCurrentRejectedAmount(totalCurrentRejected);
        total.setUnprocessedAmount(totalUnprocessed);
        
        // Calculate percentages
        if (totalClaimed.compareTo(BigDecimal.ZERO) > 0) {
            total.setInitialRejectedPercentage(
                totalInitialRejected.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
            total.setCurrentRejectedPercentage(
                totalCurrentRejected.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
            total.setProcessedAmountPercentage(
                totalProcessed.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
        }
        
        return total;
    }
    
    private List<IPOPDashboardDTO> calculateIPOPDashboard(Long officeId) {
        List<IPOPDashboardDTO> result = new ArrayList<>();
        
        try {
            // Get all activities
            List<ClaimActivity> allActivities;
            if (officeId != null) {
                allActivities = claimActivityRepository.findByOfficeId(officeId);
            } else {
                allActivities = claimActivityRepository.findAll();
            }
            
            if (allActivities == null || allActivities.isEmpty()) {
                log.warn("No activities found for officeId: {}", officeId);
                return result;
            }
            
            // Group activities by IP/OP category
            Map<String, List<ClaimActivity>> activitiesByCategory = new HashMap<>();
            
            for (ClaimActivity activity : allActivities) {
                if (activity.getClaim() != null && activity.getClaim().getClaimId() != null) {
                    String category = getIPOPCategory(activity.getClaim().getClaimId());
                    if (category != null) {
                        activitiesByCategory.computeIfAbsent(category, k -> new ArrayList<>()).add(activity);
                    }
                }
            }
            
            // Calculate metrics for each category
            for (Map.Entry<String, List<ClaimActivity>> entry : activitiesByCategory.entrySet()) {
                String category = entry.getKey();
                List<ClaimActivity> categoryActivities = entry.getValue();
                
                IPOPDashboardDTO dashboard = calculateIPOPMetrics(categoryActivities);
                dashboard.setCategory(category);
                result.add(dashboard);
            }
            
            // Sort: IP first, then OP
            result.sort(Comparator.comparing(IPOPDashboardDTO::getCategory));
            
        } catch (Exception e) {
            log.error("Error in calculateIPOPDashboard: {}", e.getMessage(), e);
        }
        
        return result;
    }
    
    private IPOPDashboardDTO calculateIPOPMetrics(List<ClaimActivity> activities) {
        IPOPDashboardDTO dashboard = new IPOPDashboardDTO();
        
        if (activities == null || activities.isEmpty()) {
            return dashboard;
        }
        
        // 1. Claimed Amount = SUM(net_amount)
        BigDecimal claimedAmount = activities.stream()
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setClaimedAmount(claimedAmount);
        
        // 2. Processed Amount = SUM(net_amount) WHERE payment_amount > 0 OR denial_code IS NOT NULL
        BigDecimal processedAmount = activities.stream()
            .filter(activity -> {
                BigDecimal paymentAmount = activity.getPaymentAmount();
                String denialCode = activity.getDenialCode();
                return (paymentAmount != null && paymentAmount.compareTo(BigDecimal.ZERO) > 0) ||
                       (denialCode != null && !denialCode.isEmpty());
            })
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setProcessedAmount(processedAmount);
        
        // 3. Paid Amount = SUM(payment_amount)
        BigDecimal paidAmount = activities.stream()
            .map(ClaimActivity::getPaymentAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setPaidAmount(paidAmount);
        
        // 4. Initial Rejected Amount = SUM(net_amount) from first claim record WHERE denial_code IS NOT NULL
        Map<String, ClaimActivity> firstRejectedByClaim = new HashMap<>();
        for (ClaimActivity activity : activities) {
            if (activity.getDenialCode() != null && !activity.getDenialCode().isEmpty() && 
                activity.getClaim() != null) {
                String claimId = activity.getClaim().getClaimId();
                if (claimId != null) {
                    ClaimActivity existing = firstRejectedByClaim.get(claimId);
                    if (existing == null || 
                        (activity.getCreatedAt() != null && existing.getCreatedAt() != null &&
                         activity.getCreatedAt().isBefore(existing.getCreatedAt()))) {
                        firstRejectedByClaim.put(claimId, activity);
                    }
                }
            }
        }
        BigDecimal initialRejectedAmount = firstRejectedByClaim.values().stream()
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setInitialRejectedAmount(initialRejectedAmount);
        
        // Initial Rejected Percentage
        BigDecimal initialRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            initialRejectedPercentage = initialRejectedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setInitialRejectedPercentage(initialRejectedPercentage);
        
        // 5. Current Rejected Amount = SUM(net_amount) from latest claim record WHERE denial_code IS NOT NULL
        Map<String, ClaimActivity> latestRejectedByClaim = new HashMap<>();
        for (ClaimActivity activity : activities) {
            if (activity.getDenialCode() != null && !activity.getDenialCode().isEmpty() && 
                activity.getClaim() != null) {
                String claimId = activity.getClaim().getClaimId();
                if (claimId != null) {
                    ClaimActivity existing = latestRejectedByClaim.get(claimId);
                    if (existing == null || 
                        (activity.getCreatedAt() != null && existing.getCreatedAt() != null &&
                         activity.getCreatedAt().isAfter(existing.getCreatedAt()))) {
                        latestRejectedByClaim.put(claimId, activity);
                    }
                }
            }
        }
        BigDecimal currentRejectedAmount = latestRejectedByClaim.values().stream()
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setCurrentRejectedAmount(currentRejectedAmount);
        
        // Current Rejected Percentage
        BigDecimal currentRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            currentRejectedPercentage = currentRejectedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setCurrentRejectedPercentage(currentRejectedPercentage);
        
        // 6. Unprocessed Amount = Claimed Amount − Processed Amount
        BigDecimal unprocessedAmount = claimedAmount.subtract(processedAmount);
        dashboard.setUnprocessedAmount(unprocessedAmount);
        
        // Processed Amount Percentage
        BigDecimal processedAmountPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            processedAmountPercentage = processedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setProcessedAmountPercentage(processedAmountPercentage);
        
        return dashboard;
    }
    
    private List<DashboardDTO> calculateDashboardMetricsByMonth(String dateField, String startDate, String endDate, Long officeId) {
        List<DashboardDTO> monthlyData = new ArrayList<>();
        
        try {
            // Get all activities with their claims
            List<ClaimActivity> allActivities;
            if (officeId != null) {
                // Filter by office ID using repository query
                allActivities = claimActivityRepository.findByOfficeId(officeId);
            } else {
                allActivities = claimActivityRepository.findAll();
            }
            
            if (allActivities == null || allActivities.isEmpty()) {
                log.warn("No activities found in database for officeId: {}", officeId);
                return monthlyData;
            }
            
            // Group activities by month based on dateField
            Map<String, List<ClaimActivity>> activitiesByMonth = new HashMap<>();
            
            for (ClaimActivity activity : allActivities) {
                try {
                    String dateStr = null;
                    if ("activity_start".equals(dateField)) {
                        dateStr = activity.getActivityStart();
                    } else if ("settlement_date".equals(dateField)) {
                        if (activity.getClaim() != null) {
                            dateStr = activity.getClaim().getSettlementDate();
                        }
                    }
                    
                    if (dateStr == null || dateStr.isEmpty()) {
                        continue;
                    }
                    
                    // Parse date and extract year-month
                    LocalDate date = parseDateFromString(dateStr);
                    if (date != null) {
                        String yearMonth = String.format("%04d-%02d", date.getYear(), date.getMonthValue());
                        activitiesByMonth.computeIfAbsent(yearMonth, k -> new ArrayList<>()).add(activity);
                    }
                } catch (Exception e) {
                    log.debug("Error parsing date for activity {}: {}", activity.getId(), e.getMessage());
                    // Continue with next activity
                }
            }
            
            if (activitiesByMonth.isEmpty()) {
                log.warn("No activities found with valid dates for dateField: {}", dateField);
                return monthlyData;
            }
            
            // Calculate metrics for each month
            for (Map.Entry<String, List<ClaimActivity>> entry : activitiesByMonth.entrySet()) {
                try {
                    String yearMonth = entry.getKey();
                    List<ClaimActivity> monthActivities = entry.getValue();
                    
                    String[] parts = yearMonth.split("-");
                    int year = Integer.parseInt(parts[0]);
                    int month = Integer.parseInt(parts[1]);
                    
                    DashboardDTO dashboard = calculateDashboardMetricsForMonthFromActivities(monthActivities, dateField);
                    if (dashboard != null) {
                        dashboard.setYearMonth(yearMonth);
                        dashboard.setMonth(getMonthAbbreviation(month));
                        monthlyData.add(dashboard);
                    }
                } catch (Exception e) {
                    log.error("Error processing month {}: {}", entry.getKey(), e.getMessage(), e);
                    // Continue with next month
                }
            }
            
            // Sort by year-month
            monthlyData.sort(Comparator.comparing(DashboardDTO::getYearMonth));
            
            // Calculate and add total row
            if (!monthlyData.isEmpty()) {
                DashboardDTO total = calculateTotalRow(monthlyData);
                if (total != null) {
                    monthlyData.add(total);
                }
            }
        } catch (Exception e) {
            log.error("Error in calculateDashboardMetricsByMonth: {}", e.getMessage(), e);
        }
        
        return monthlyData;
    }
    
    private LocalDate parseDateFromString(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        
        // Try DD/MM/YYYY format first (e.g., "31/12/2025 11:25")
        try {
            if (dateStr.contains("/")) {
                // Extract date part before space if time is present
                String datePart = dateStr.split(" ")[0].trim();
                String[] parts = datePart.split("/");
                if (parts.length == 3) {
                    int day = Integer.parseInt(parts[0]);
                    int month = Integer.parseInt(parts[1]);
                    int year = Integer.parseInt(parts[2]);
                    return LocalDate.of(year, month, day);
                }
            }
        } catch (Exception e) {
            // Continue to try other formats
        }
        
        // Try ISO format (YYYY-MM-DD)
        try {
            if (dateStr.length() >= 10) {
                return LocalDate.parse(dateStr.substring(0, 10), DateTimeFormatter.ISO_LOCAL_DATE);
            }
        } catch (Exception e) {
            // Continue
        }
        
        return null;
    }
    
    // Medical Denial Codes
    private static final Set<String> MEDICAL_DENIAL_CODES = Set.of(
        "MNEC-003", "MNEC-004", "MNEC-005", "MNEC-006", "MNEC-007",
        "NCOV-001", "NCOV-002", "NCOV-003",
        "PRCE-001", "PRCE-002", "PRCE-003", "PRCE-006", "PRCE-007", "PRCE-010", "PRCE-011",
        "DRG-005",
        "SURC-001"
    );
    
    // Technical/Other Denial Codes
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
    
    private DashboardDTO calculateDashboardMetricsForMonthFromActivities(List<ClaimActivity> activities, String dateField) {
        DashboardDTO dashboard = new DashboardDTO();
        
        if (activities == null || activities.isEmpty()) {
            return dashboard;
        }
        
        // Filter activities by date field if needed
        List<ClaimActivity> filteredActivities = activities.stream()
            .filter(activity -> {
                if ("activity_start".equals(dateField)) {
                    return activity.getActivityStart() != null && !activity.getActivityStart().isEmpty();
                } else if ("settlement_date".equals(dateField)) {
                    return activity.getClaim() != null && 
                           activity.getClaim().getSettlementDate() != null && 
                           !activity.getClaim().getSettlementDate().isEmpty();
                }
                return true;
            })
            .collect(Collectors.toList());
        
        // 1. Claimed Amount = SUM(net_amount)
        BigDecimal claimedAmount = filteredActivities.stream()
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setClaimedAmount(claimedAmount);
        
        // 2. Processed Amount = SUM(net_amount) WHERE payment_amount > 0 OR denial_code IS NOT NULL
        BigDecimal processedAmount = filteredActivities.stream()
            .filter(activity -> {
                BigDecimal paymentAmount = activity.getPaymentAmount();
                String denialCode = activity.getDenialCode();
                return (paymentAmount != null && paymentAmount.compareTo(BigDecimal.ZERO) > 0) ||
                       (denialCode != null && !denialCode.isEmpty());
            })
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setProcessedAmount(processedAmount);
        
        // 3. Paid Amount = SUM(payment_amount)
        BigDecimal paidAmount = filteredActivities.stream()
            .map(ClaimActivity::getPaymentAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setPaidAmount(paidAmount);
        
        // 4. Initial rejected amount - First activity per claim_id with denial code
        Map<String, ClaimActivity> firstRejectedByClaim = new HashMap<>();
        for (ClaimActivity activity : filteredActivities) {
            if (activity.getDenialCode() != null && !activity.getDenialCode().isEmpty() && 
                activity.getClaim() != null) {
                String claimId = activity.getClaim().getClaimId();
                if (claimId != null) {
                    ClaimActivity existing = firstRejectedByClaim.get(claimId);
                    if (existing == null || 
                        (activity.getCreatedAt() != null && existing.getCreatedAt() != null &&
                         activity.getCreatedAt().isBefore(existing.getCreatedAt()))) {
                        firstRejectedByClaim.put(claimId, activity);
                    }
                }
            }
        }
        BigDecimal initialRejectedAmount = firstRejectedByClaim.values().stream()
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setInitialRejectedAmount(initialRejectedAmount);
        
        // Initial Rej%
        BigDecimal initialRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            initialRejectedPercentage = initialRejectedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setInitialRejectedPercentage(initialRejectedPercentage);
        
        // 5. Current rejected amount - Latest activity per claim_id with denial code
        Map<String, ClaimActivity> latestRejectedByClaim = new HashMap<>();
        for (ClaimActivity activity : filteredActivities) {
            if (activity.getDenialCode() != null && !activity.getDenialCode().isEmpty() && 
                activity.getClaim() != null) {
                String claimId = activity.getClaim().getClaimId();
                if (claimId != null) {
                    ClaimActivity existing = latestRejectedByClaim.get(claimId);
                    if (existing == null || 
                        (activity.getCreatedAt() != null && existing.getCreatedAt() != null &&
                         activity.getCreatedAt().isAfter(existing.getCreatedAt()))) {
                        latestRejectedByClaim.put(claimId, activity);
                    }
                }
            }
        }
        BigDecimal currentRejectedAmount = latestRejectedByClaim.values().stream()
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        dashboard.setCurrentRejectedAmount(currentRejectedAmount);
        
        // Curr. Rej%
        BigDecimal currentRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            currentRejectedPercentage = currentRejectedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setCurrentRejectedPercentage(currentRejectedPercentage);
        
        // 6. Unprocessed Amount = Claimed Amount − Processed Amount
        BigDecimal unprocessedAmount = claimedAmount.subtract(processedAmount);
        dashboard.setUnprocessedAmount(unprocessedAmount);
        
        // Processed Amount%
        BigDecimal processedAmountPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            processedAmountPercentage = processedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setProcessedAmountPercentage(processedAmountPercentage);
        
        // 7. Contribution = Initial Rejection − Current Rejection
        // Only for claim_ids with multiple activities with denial codes
        // Only includes Medical and Technical & Other denials
        BigDecimal contribution = calculateContribution(filteredActivities);
        dashboard.setContribution(contribution);
        
        // 8. Medical and Technical denials separation using hardcoded denial codes
        BigDecimal currentMedicalRejected = BigDecimal.ZERO;
        BigDecimal currentTechnicalRejected = BigDecimal.ZERO;
        
        for (ClaimActivity activity : latestRejectedByClaim.values()) {
            String denialCode = activity.getDenialCode();
            BigDecimal netAmount = activity.getNetAmount();
            
            if (denialCode != null && !denialCode.isEmpty() && netAmount != null) {
                if (MEDICAL_DENIAL_CODES.contains(denialCode)) {
                    currentMedicalRejected = currentMedicalRejected.add(netAmount);
                } else if (TECHNICAL_DENIAL_CODES.contains(denialCode)) {
                    currentTechnicalRejected = currentTechnicalRejected.add(netAmount);
                }
            }
        }
        
        dashboard.setCurrentMedicalRejectedAmount(currentMedicalRejected);
        dashboard.setCurrentTechnicalRejectedAmount(currentTechnicalRejected);
        
        // % (Medical Denials)
        BigDecimal medicalRejectedPercentage = BigDecimal.ZERO;
        if (currentRejectedAmount.compareTo(BigDecimal.ZERO) > 0) {
            medicalRejectedPercentage = currentMedicalRejected
                .divide(currentRejectedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setMedicalRejectedPercentage(medicalRejectedPercentage);
        
        // % (Technical & Other Denials)
        BigDecimal technicalRejectedPercentage = BigDecimal.ZERO;
        if (currentRejectedAmount.compareTo(BigDecimal.ZERO) > 0) {
            technicalRejectedPercentage = currentTechnicalRejected
                .divide(currentRejectedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setTechnicalRejectedPercentage(technicalRejectedPercentage);
        
        // 9. Medical Denials RR%
        BigDecimal medicalDenialsRR = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            medicalDenialsRR = currentMedicalRejected
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setMedicalDenialsRR(medicalDenialsRR);
        
        // 10. Technical Denial RR%
        BigDecimal technicalDenialRR = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            technicalDenialRR = currentTechnicalRejected
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setTechnicalDenialRR(technicalDenialRR);
        
        return dashboard;
    }
    
    /**
     * Calculate Contribution = Initial Rejection − Current Rejection
     * Only for claim_ids that have multiple records in the claims table
     * Only includes Medical and Technical & Other denials
     * If claim_id has only one record in claims table, skip it
     */
    private BigDecimal calculateContribution(List<ClaimActivity> activities) {
        // Group activities by claim_id (string value) that have denial codes (medical or technical only)
        Map<String, List<ClaimActivity>> activitiesByClaimId = new HashMap<>();
        
        for (ClaimActivity activity : activities) {
            if (activity.getDenialCode() != null && !activity.getDenialCode().isEmpty() && 
                activity.getClaim() != null) {
                String denialCode = activity.getDenialCode();
                // Only include medical and technical denials
                if (MEDICAL_DENIAL_CODES.contains(denialCode) || TECHNICAL_DENIAL_CODES.contains(denialCode)) {
                    String claimId = activity.getClaim().getClaimId();
                    if (claimId != null) {
                        activitiesByClaimId.computeIfAbsent(claimId, k -> new ArrayList<>()).add(activity);
                    }
                }
            }
        }
        
        BigDecimal totalContribution = BigDecimal.ZERO;
        
        // For each claim_id, check if it has multiple records in claims table
        for (Map.Entry<String, List<ClaimActivity>> entry : activitiesByClaimId.entrySet()) {
            List<ClaimActivity> claimActivities = entry.getValue();
            
            // Count distinct Claim records (by Claim.id) for this claim_id
            Set<Long> distinctClaimIds = claimActivities.stream()
                .map(activity -> activity.getClaim() != null ? activity.getClaim().getId() : null)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
            
            // Skip if only one Claim record exists for this claim_id in the claims table
            if (distinctClaimIds.size() <= 1) {
                continue;
            }
            
            // Sort by created_at to find first and last activity
            claimActivities.sort(Comparator.comparing(
                ClaimActivity::getCreatedAt,
                Comparator.nullsLast(Comparator.naturalOrder())
            ));
            
            // First activity (initial rejection)
            ClaimActivity firstActivity = claimActivities.get(0);
            BigDecimal initialRejection = firstActivity.getNetAmount() != null 
                ? firstActivity.getNetAmount() 
                : BigDecimal.ZERO;
            
            // Last activity (current rejection)
            ClaimActivity lastActivity = claimActivities.get(claimActivities.size() - 1);
            BigDecimal currentRejection = lastActivity.getNetAmount() != null 
                ? lastActivity.getNetAmount() 
                : BigDecimal.ZERO;
            
            // Contribution = Initial - Current
            BigDecimal claimContribution = initialRejection.subtract(currentRejection);
            totalContribution = totalContribution.add(claimContribution);
        }
        
        return totalContribution;
    }
    
    
    private DashboardDTO calculateDashboardMetricsForMonth(String dateField, String monthStart, String monthEnd) {
        DashboardDTO dashboard = new DashboardDTO();
        
        // Build base query conditions for this month
        String dateCondition = buildDateCondition(dateField, monthStart, monthEnd);
        
        // 1. Claimed Amount - sum of gross amount in activity
        BigDecimal claimedAmount = calculateSum("claim_activities", "gross_amount", dateCondition, "");
        dashboard.setClaimedAmount(claimedAmount != null ? claimedAmount : BigDecimal.ZERO);
        
        // 2. Processed Amount - sum of net amount in activity
        BigDecimal processedAmount = calculateSum("claim_activities", "net_amount", dateCondition, "");
        dashboard.setProcessedAmount(processedAmount != null ? processedAmount : BigDecimal.ZERO);
        
        // 3. Paid amount - sum of payment amount in activity
        BigDecimal paidAmount = calculateSum("claim_activities", "payment_amount", dateCondition, "");
        dashboard.setPaidAmount(paidAmount != null ? paidAmount : BigDecimal.ZERO);
        
        // 4. Initial rejected amount - Rejected amount in first claim record
        BigDecimal initialRejectedAmount = calculateInitialRejectedAmount(dateCondition);
        dashboard.setInitialRejectedAmount(initialRejectedAmount != null ? initialRejectedAmount : BigDecimal.ZERO);
        
        // Initial Rej% = (Initial Rejected Amount ÷ Claimed Amount) × 100
        BigDecimal initialRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount != null && claimedAmount.compareTo(BigDecimal.ZERO) > 0 && initialRejectedAmount != null) {
            initialRejectedPercentage = initialRejectedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setInitialRejectedPercentage(initialRejectedPercentage);
        
        // 5. Current rejected amount - Rejected amount in latest claim record
        BigDecimal currentRejectedAmount = calculateCurrentRejectedAmount(dateCondition);
        dashboard.setCurrentRejectedAmount(currentRejectedAmount != null ? currentRejectedAmount : BigDecimal.ZERO);
        
        // Curr. Rej% = (Current Rejected Amount ÷ Claimed Amount) × 100
        BigDecimal currentRejectedPercentage = BigDecimal.ZERO;
        if (claimedAmount != null && claimedAmount.compareTo(BigDecimal.ZERO) > 0 && currentRejectedAmount != null) {
            currentRejectedPercentage = currentRejectedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setCurrentRejectedPercentage(currentRejectedPercentage);
        
        // 6. Unprocessed Amount = Claimed Amount − Processed Amount
        BigDecimal unprocessedAmount = claimedAmount != null && processedAmount != null
            ? claimedAmount.subtract(processedAmount)
            : BigDecimal.ZERO;
        dashboard.setUnprocessedAmount(unprocessedAmount);
        
        // Processed Amount% = (Processed Amount ÷ Claimed Amount) × 100
        BigDecimal processedAmountPercentage = BigDecimal.ZERO;
        if (claimedAmount != null && claimedAmount.compareTo(BigDecimal.ZERO) > 0 && processedAmount != null) {
            processedAmountPercentage = processedAmount
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setProcessedAmountPercentage(processedAmountPercentage);
        
        // 7. Contribution = Initial Rejection − Current Rejection
        BigDecimal contribution = initialRejectedAmount != null && currentRejectedAmount != null
            ? initialRejectedAmount.subtract(currentRejectedAmount)
            : BigDecimal.ZERO;
        dashboard.setContribution(contribution);
        
        // 8. Medical and Technical denials separation
        Map<String, BigDecimal> rejectionByType = calculateRejectionByType(dateCondition);
        BigDecimal currentMedicalRejected = rejectionByType.getOrDefault("Medical", BigDecimal.ZERO);
        BigDecimal currentTechnicalRejected = rejectionByType.getOrDefault("Technical & Other", BigDecimal.ZERO);
        
        // Also check for "Technical" if "Technical & Other" doesn't exist
        if (currentTechnicalRejected.equals(BigDecimal.ZERO)) {
            currentTechnicalRejected = rejectionByType.getOrDefault("Technical", BigDecimal.ZERO);
        }
        
        dashboard.setCurrentMedicalRejectedAmount(currentMedicalRejected);
        dashboard.setCurrentTechnicalRejectedAmount(currentTechnicalRejected);
        
        // % (Medical Denials) = (Medical Rejected Amount ÷ Current Rejected Amount) × 100
        BigDecimal medicalRejectedPercentage = BigDecimal.ZERO;
        if (currentRejectedAmount != null && currentRejectedAmount.compareTo(BigDecimal.ZERO) > 0 && currentMedicalRejected != null) {
            medicalRejectedPercentage = currentMedicalRejected
                .divide(currentRejectedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setMedicalRejectedPercentage(medicalRejectedPercentage);
        
        // % (Technical & Other Denials) = (Technical Rejected Amount ÷ Current Rejected Amount) × 100
        BigDecimal technicalRejectedPercentage = BigDecimal.ZERO;
        if (currentRejectedAmount != null && currentRejectedAmount.compareTo(BigDecimal.ZERO) > 0 && currentTechnicalRejected != null) {
            technicalRejectedPercentage = currentTechnicalRejected
                .divide(currentRejectedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setTechnicalRejectedPercentage(technicalRejectedPercentage);
        
        // 9. Medical Denials RR% = (Current Medical Rejected Amount ÷ Claimed Amount) × 100
        BigDecimal medicalDenialsRR = BigDecimal.ZERO;
        if (claimedAmount != null && claimedAmount.compareTo(BigDecimal.ZERO) > 0 && currentMedicalRejected != null) {
            medicalDenialsRR = currentMedicalRejected
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setMedicalDenialsRR(medicalDenialsRR);
        
        // 10. Technical Denial RR% = (Current Technical Rejected Amount ÷ Claimed Amount) × 100
        BigDecimal technicalDenialRR = BigDecimal.ZERO;
        if (claimedAmount != null && claimedAmount.compareTo(BigDecimal.ZERO) > 0 && currentTechnicalRejected != null) {
            technicalDenialRR = currentTechnicalRejected
                .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
        }
        dashboard.setTechnicalDenialRR(technicalDenialRR);
        
        return dashboard;
    }
    
    private DashboardDTO calculateTotalRow(List<DashboardDTO> monthlyData) {
        DashboardDTO total = new DashboardDTO();
        total.setMonth("Total");
        total.setYearMonth("9999-99"); // For sorting at the end
        
        BigDecimal totalClaimed = BigDecimal.ZERO;
        BigDecimal totalProcessed = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalInitialRejected = BigDecimal.ZERO;
        BigDecimal totalCurrentRejected = BigDecimal.ZERO;
        BigDecimal totalUnprocessed = BigDecimal.ZERO;
        BigDecimal totalMedicalRejected = BigDecimal.ZERO;
        BigDecimal totalTechnicalRejected = BigDecimal.ZERO;
        BigDecimal totalContribution = BigDecimal.ZERO;
        
        for (DashboardDTO month : monthlyData) {
            if (month.getClaimedAmount() != null) totalClaimed = totalClaimed.add(month.getClaimedAmount());
            if (month.getProcessedAmount() != null) totalProcessed = totalProcessed.add(month.getProcessedAmount());
            if (month.getPaidAmount() != null) totalPaid = totalPaid.add(month.getPaidAmount());
            if (month.getInitialRejectedAmount() != null) totalInitialRejected = totalInitialRejected.add(month.getInitialRejectedAmount());
            if (month.getCurrentRejectedAmount() != null) totalCurrentRejected = totalCurrentRejected.add(month.getCurrentRejectedAmount());
            if (month.getUnprocessedAmount() != null) totalUnprocessed = totalUnprocessed.add(month.getUnprocessedAmount());
            if (month.getCurrentMedicalRejectedAmount() != null) totalMedicalRejected = totalMedicalRejected.add(month.getCurrentMedicalRejectedAmount());
            if (month.getCurrentTechnicalRejectedAmount() != null) totalTechnicalRejected = totalTechnicalRejected.add(month.getCurrentTechnicalRejectedAmount());
            if (month.getContribution() != null) totalContribution = totalContribution.add(month.getContribution());
        }
        
        total.setClaimedAmount(totalClaimed);
        total.setProcessedAmount(totalProcessed);
        total.setPaidAmount(totalPaid);
        total.setInitialRejectedAmount(totalInitialRejected);
        total.setCurrentRejectedAmount(totalCurrentRejected);
        total.setUnprocessedAmount(totalUnprocessed);
        total.setCurrentMedicalRejectedAmount(totalMedicalRejected);
        total.setCurrentTechnicalRejectedAmount(totalTechnicalRejected);
        
        // Calculate percentages for total
        if (totalClaimed.compareTo(BigDecimal.ZERO) > 0) {
            total.setInitialRejectedPercentage(
                totalInitialRejected.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
            total.setCurrentRejectedPercentage(
                totalCurrentRejected.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
            total.setProcessedAmountPercentage(
                totalProcessed.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
            total.setMedicalDenialsRR(
                totalMedicalRejected.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
            total.setTechnicalDenialRR(
                totalTechnicalRejected.divide(totalClaimed, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
        }
        
        if (totalCurrentRejected.compareTo(BigDecimal.ZERO) > 0) {
            total.setMedicalRejectedPercentage(
                totalMedicalRejected.divide(totalCurrentRejected, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
            total.setTechnicalRejectedPercentage(
                totalTechnicalRejected.divide(totalCurrentRejected, 2, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            );
        }
        
        // Sum monthly contributions instead of recalculating
        total.setContribution(totalContribution);
        
        return total;
    }
    
    private List<String> getMonthsWithData(String dateField, String startDate, String endDate) {
        // Handle DD/MM/YYYY format: extract year-month using STR_TO_DATE
        String dateColumn = "activity_start".equals(dateField) ? "ca.activity_start" : "c.settlement_date";
        
        // Build query without String.format to avoid format specifier issues
        String queryStr = 
            "SELECT DISTINCT " +
            "CASE " +
            "  WHEN STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y') IS NOT NULL THEN DATE_FORMAT(STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y'), '%Y-%m') " +
            "  WHEN STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y %H:%i') IS NOT NULL THEN DATE_FORMAT(STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y %H:%i'), '%Y-%m') " +
            "  WHEN STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y %H:%i:%s') IS NOT NULL THEN DATE_FORMAT(STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y %H:%i:%s'), '%Y-%m') " +
            "  WHEN STR_TO_DATE(" + dateColumn + ", '%Y-%m-%d') IS NOT NULL THEN DATE_FORMAT(STR_TO_DATE(" + dateColumn + ", '%Y-%m-%d'), '%Y-%m') " +
            "  WHEN STR_TO_DATE(" + dateColumn + ", '%Y-%m-%d %H:%i:%s') IS NOT NULL THEN DATE_FORMAT(STR_TO_DATE(" + dateColumn + ", '%Y-%m-%d %H:%i:%s'), '%Y-%m') " +
            "  WHEN SUBSTRING(" + dateColumn + ", 1, 7) REGEXP '^[0-9]{4}-[0-9]{2}$' THEN SUBSTRING(" + dateColumn + ", 1, 7) " +
            "  ELSE NULL " +
            "END as year_month " +
            "FROM claim_activities ca " +
            "INNER JOIN claims c ON ca.claim_id = c.id " +
            "WHERE " + dateColumn + " IS NOT NULL AND " + dateColumn + " != '' " +
            "AND LENGTH(" + dateColumn + ") >= 7";
        
        if (startDate != null && !startDate.isEmpty()) {
            queryStr += 
                " AND (" +
                "  STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y') >= STR_TO_DATE('" + startDate + "', '%Y-%m-%d') " +
                "  OR STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y %H:%i') >= STR_TO_DATE('" + startDate + "', '%Y-%m-%d') " +
                "  OR STR_TO_DATE(" + dateColumn + ", '%Y-%m-%d') >= STR_TO_DATE('" + startDate + "', '%Y-%m-%d')" +
                ")";
        }
        if (endDate != null && !endDate.isEmpty()) {
            queryStr += 
                " AND (" +
                "  STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y') <= STR_TO_DATE('" + endDate + "', '%Y-%m-%d') " +
                "  OR STR_TO_DATE(" + dateColumn + ", '%d/%m/%Y %H:%i') <= STR_TO_DATE('" + endDate + "', '%Y-%m-%d') " +
                "  OR STR_TO_DATE(" + dateColumn + ", '%Y-%m-%d') <= STR_TO_DATE('" + endDate + "', '%Y-%m-%d')" +
                ")";
        }
        
        queryStr += " AND year_month IS NOT NULL ORDER BY year_month";
        
        try {
            log.debug("Executing query: {}", queryStr);
            Query query = entityManager.createNativeQuery(queryStr);
            @SuppressWarnings("unchecked")
            List<Object> results = query.getResultList();
            List<String> months = results.stream()
                .filter(r -> r != null)
                .map(r -> r.toString())
                .distinct()
                .collect(Collectors.toList());
            log.debug("Found {} months: {}", months.size(), months);
            return months;
        } catch (Exception e) {
            log.error("Error getting months with data: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }
    
    private String getMonthAbbreviation(int month) {
        String[] months = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
        if (month >= 1 && month <= 12) {
            return months[month - 1];
        }
        return String.valueOf(month);
    }
    
    private String buildDateCondition(String dateField, String startDate, String endDate) {
        StringBuilder condition = new StringBuilder();
        
        if ("activity_start".equals(dateField)) {
            condition.append("ca.activity_start IS NOT NULL AND ca.activity_start != ''");
            if (startDate != null && !startDate.isEmpty()) {
                condition.append(" AND ");
                condition.append(buildDateComparison("ca.activity_start", startDate, ">="));
            }
            if (endDate != null && !endDate.isEmpty()) {
                condition.append(" AND ");
                condition.append(buildDateComparison("ca.activity_start", endDate, "<="));
            }
        } else if ("settlement_date".equals(dateField)) {
            condition.append("c.settlement_date IS NOT NULL AND c.settlement_date != ''");
            if (startDate != null && !startDate.isEmpty()) {
                condition.append(" AND ");
                condition.append(buildDateComparison("c.settlement_date", startDate, ">="));
            }
            if (endDate != null && !endDate.isEmpty()) {
                condition.append(" AND ");
                condition.append(buildDateComparison("c.settlement_date", endDate, "<="));
            }
        } else {
            // Default: no date filtering
            condition.append("1=1");
        }
        
        return condition.toString();
    }
    
    private String buildDateComparison(String field, String dateValue, String operator) {
        // Try to parse the date to validate format
        LocalDate parsedDate = parseDate(dateValue);
        if (parsedDate != null) {
            // For TEXT fields, use STR_TO_DATE with flexible format handling
            // Support DD/MM/YYYY format (e.g., "31/12/2025 11:25")
            String dateStr = parsedDate.toString();
            return String.format(
                "(STR_TO_DATE(%s, '%%d/%%m/%%Y') %s STR_TO_DATE('%s', '%%Y-%%m-%%d') " +
                "OR STR_TO_DATE(%s, '%%d/%%m/%%Y %%H:%%i') %s STR_TO_DATE('%s', '%%Y-%%m-%%d') " +
                "OR STR_TO_DATE(%s, '%%d/%%m/%%Y %%H:%%i:%%s') %s STR_TO_DATE('%s', '%%Y-%%m-%%d') " +
                "OR STR_TO_DATE(%s, '%%Y-%%m-%%d') %s STR_TO_DATE('%s', '%%Y-%%m-%%d') " +
                "OR STR_TO_DATE(%s, '%%Y-%%m-%%d %%H:%%i:%%s') %s STR_TO_DATE('%s', '%%Y-%%m-%%d'))",
                field, operator, dateStr,
                field, operator, dateStr,
                field, operator, dateStr,
                field, operator, dateStr,
                field, operator, dateStr
            );
        }
        // Fallback to string comparison (less reliable but works for simple cases)
        return String.format("%s %s '%s'", field, operator, dateValue);
    }
    
    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        
        // Try DD/MM/YYYY format first (e.g., "31/12/2025 11:25")
        try {
            if (dateStr.contains("/")) {
                // Extract date part before space if time is present
                String datePart = dateStr.split(" ")[0];
                String[] parts = datePart.split("/");
                if (parts.length == 3) {
                    int day = Integer.parseInt(parts[0]);
                    int month = Integer.parseInt(parts[1]);
                    int year = Integer.parseInt(parts[2]);
                    return LocalDate.of(year, month, day);
                }
            }
        } catch (Exception e) {
            // Continue to try other formats
        }
        
        // Try ISO format (YYYY-MM-DD)
        try {
            if (dateStr.length() >= 10) {
                return LocalDate.parse(dateStr.substring(0, 10), DateTimeFormatter.ISO_LOCAL_DATE);
            } else {
                return LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE);
            }
        } catch (DateTimeParseException e) {
            // Try other formats
            for (DateTimeFormatter formatter : DATE_FORMATTERS) {
                try {
                    if (dateStr.length() > 10) {
                        return LocalDate.parse(dateStr.substring(0, Math.min(10, dateStr.length())), DateTimeFormatter.ISO_LOCAL_DATE);
                    } else {
                        return LocalDate.parse(dateStr, formatter);
                    }
                } catch (DateTimeParseException ex) {
                    // Try next formatter
                }
            }
        }
        
        // Final fallback
        try {
            return LocalDate.parse(dateStr.substring(0, Math.min(10, dateStr.length())), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (Exception e) {
            log.warn("Could not parse date: {}", dateStr);
            return null;
        }
    }
    
    private BigDecimal calculateSum(String table, String column, String dateCondition, String joinType) {
        String queryStr = String.format(
            "SELECT COALESCE(SUM(ca.%s), 0) FROM claim_activities ca " +
            "INNER JOIN claims c ON ca.claim_id = c.id " +
            "WHERE ca.%s IS NOT NULL AND (%s)",
            column, column, dateCondition
        );
        
        try {
            Query query = entityManager.createNativeQuery(queryStr);
            Object result = query.getSingleResult();
            if (result instanceof BigDecimal) {
                return (BigDecimal) result;
            } else if (result instanceof Number) {
                return BigDecimal.valueOf(((Number) result).doubleValue());
            }
            return BigDecimal.ZERO;
        } catch (Exception e) {
            log.error("Error calculating sum for {}: {}", column, e.getMessage());
            return BigDecimal.ZERO;
        }
    }
    
    private BigDecimal calculateInitialRejectedAmount(String dateCondition) {
        // Simplified: Get sum of net_amount for activities with denial_code, grouped by claim_id
        // For initial rejection, we'll use a simpler approach - sum all rejected amounts
        // Note: This is a simplified version. For true "first" record, we'd need more complex logic
        String queryStr = String.format(
            "SELECT COALESCE(SUM(ca.net_amount), 0) " +
            "FROM claim_activities ca " +
            "INNER JOIN claims c ON ca.claim_id = c.id " +
            "WHERE ca.denial_code IS NOT NULL AND ca.denial_code != '' " +
            "AND (%s) " +
            "AND ca.id IN (" +
            "  SELECT MIN(ca2.id) " +
            "  FROM claim_activities ca2 " +
            "  INNER JOIN claims c2 ON ca2.claim_id = c2.id " +
            "  WHERE ca2.denial_code IS NOT NULL AND ca2.denial_code != '' " +
            "  AND (%s) " +
            "  GROUP BY c2.claim_id" +
            ")",
            dateCondition, dateCondition
        );
        
        try {
            Query query = entityManager.createNativeQuery(queryStr);
            Object result = query.getSingleResult();
            if (result instanceof BigDecimal) {
                return (BigDecimal) result;
            } else if (result instanceof Number) {
                return BigDecimal.valueOf(((Number) result).doubleValue());
            }
            return BigDecimal.ZERO;
        } catch (Exception e) {
            log.error("Error calculating initial rejected amount: {}", e.getMessage(), e);
            return BigDecimal.ZERO;
        }
    }
    
    private BigDecimal calculateCurrentRejectedAmount(String dateCondition) {
        // Simplified: Get sum of net_amount for latest activities with denial_code per claim_id
        String queryStr = String.format(
            "SELECT COALESCE(SUM(ca.net_amount), 0) " +
            "FROM claim_activities ca " +
            "INNER JOIN claims c ON ca.claim_id = c.id " +
            "WHERE ca.denial_code IS NOT NULL AND ca.denial_code != '' " +
            "AND (%s) " +
            "AND ca.id IN (" +
            "  SELECT MAX(ca2.id) " +
            "  FROM claim_activities ca2 " +
            "  INNER JOIN claims c2 ON ca2.claim_id = c2.id " +
            "  WHERE ca2.denial_code IS NOT NULL AND ca2.denial_code != '' " +
            "  AND (%s) " +
            "  GROUP BY c2.claim_id" +
            ")",
            dateCondition, dateCondition
        );
        
        try {
            Query query = entityManager.createNativeQuery(queryStr);
            Object result = query.getSingleResult();
            if (result instanceof BigDecimal) {
                return (BigDecimal) result;
            } else if (result instanceof Number) {
                return BigDecimal.valueOf(((Number) result).doubleValue());
            }
            return BigDecimal.ZERO;
        } catch (Exception e) {
            log.error("Error calculating current rejected amount: {}", e.getMessage(), e);
            return BigDecimal.ZERO;
        }
    }
    
    private BigDecimal calculateUnprocessedAmount(String dateCondition) {
        String queryStr = String.format(
            "SELECT COALESCE(SUM(ca.net_amount), 0) FROM claim_activities ca " +
            "INNER JOIN claims c ON ca.claim_id = c.id " +
            "WHERE (ca.payment_amount = 0 OR ca.payment_amount IS NULL) " +
            "AND ca.denial_code IS NULL AND (%s)",
            dateCondition
        );
        
        try {
            Query query = entityManager.createNativeQuery(queryStr);
            Object result = query.getSingleResult();
            if (result instanceof BigDecimal) {
                return (BigDecimal) result;
            } else if (result instanceof Number) {
                return BigDecimal.valueOf(((Number) result).doubleValue());
            }
            return BigDecimal.ZERO;
        } catch (Exception e) {
            log.error("Error calculating unprocessed amount: {}", e.getMessage());
            return BigDecimal.ZERO;
        }
    }
    
    private Map<String, BigDecimal> calculateRejectionByType(String dateCondition) {
        // Get current rejected amounts separated by denial type (Medical vs Technical & Other)
        // Using MAX id to get latest activity per claim_id
        String queryStr = String.format(
            "SELECT COALESCE(dc.denial_type, 'Unknown'), COALESCE(SUM(ca.net_amount), 0) " +
            "FROM claim_activities ca " +
            "INNER JOIN claims c ON ca.claim_id = c.id " +
            "LEFT JOIN denial_codes dc ON ca.denial_code = dc.denial_code " +
            "WHERE ca.denial_code IS NOT NULL AND ca.denial_code != '' " +
            "AND (%s) " +
            "AND ca.id IN (" +
            "  SELECT MAX(ca2.id) " +
            "  FROM claim_activities ca2 " +
            "  INNER JOIN claims c2 ON ca2.claim_id = c2.id " +
            "  WHERE ca2.denial_code IS NOT NULL AND ca2.denial_code != '' " +
            "  AND (%s) " +
            "  GROUP BY c2.claim_id" +
            ") " +
            "GROUP BY COALESCE(dc.denial_type, 'Unknown')",
            dateCondition, dateCondition
        );
        
        try {
            Query query = entityManager.createNativeQuery(queryStr);
            @SuppressWarnings("unchecked")
            List<Object[]> results = query.getResultList();
            
            return results.stream()
                .collect(Collectors.toMap(
                    row -> (String) (row[0] != null ? row[0] : "Unknown"),
                    row -> {
                        if (row[1] instanceof BigDecimal) {
                            return (BigDecimal) row[1];
                        } else if (row[1] instanceof Number) {
                            return BigDecimal.valueOf(((Number) row[1]).doubleValue());
                        }
                        return BigDecimal.ZERO;
                    }
                ));
        } catch (Exception e) {
            log.error("Error calculating rejection by type: {}", e.getMessage(), e);
            return Map.of();
        }
    }

    private List<ClaimActivity> retainActivitiesForLatestClaimRowOnly(List<ClaimActivity> all) {
        Map<String, Long> keyToMaxClaimPk = new HashMap<>();
        for (ClaimActivity activity : all) {
            if (activity.getClaim() == null) {
                continue;
            }
            Claim c = activity.getClaim();
            String key = c.getClaimId() != null ? c.getClaimId() : "__pk__:" + c.getId();
            Long pk = c.getId();
            keyToMaxClaimPk.merge(key, pk, Long::max);
        }
        return all.stream()
            .filter(a -> a.getClaim() != null)
            .filter(a -> {
                Claim c = a.getClaim();
                String key = c.getClaimId() != null ? c.getClaimId() : "__pk__:" + c.getId();
                return Objects.equals(keyToMaxClaimPk.get(key), c.getId());
            })
            .collect(Collectors.toList());
    }

    private UnprocessedMonthDTO buildUnprocessedMetricsFromActivities(List<ClaimActivity> activities) {
        UnprocessedMonthDTO dto = new UnprocessedMonthDTO();
        if (activities == null || activities.isEmpty()) {
            dto.setClaimedAmount(BigDecimal.ZERO);
            dto.setProcessedAmount(BigDecimal.ZERO);
            dto.setUnprocessedAmount(BigDecimal.ZERO);
            return dto;
        }
        List<ClaimActivity> filtered = activities.stream()
            .filter(a -> a.getClaim() != null
                && a.getClaim().getSettlementDate() != null
                && !a.getClaim().getSettlementDate().isEmpty())
            .collect(Collectors.toList());

        BigDecimal claimedAmount = filtered.stream()
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal processedAmount = filtered.stream()
            .filter(activity -> {
                BigDecimal paymentAmount = activity.getPaymentAmount();
                String denialCode = activity.getDenialCode();
                return (paymentAmount != null && paymentAmount.compareTo(BigDecimal.ZERO) > 0)
                    || (denialCode != null && !denialCode.isEmpty());
            })
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        dto.setClaimedAmount(claimedAmount);
        dto.setProcessedAmount(processedAmount);
        dto.setUnprocessedAmount(claimedAmount.subtract(processedAmount));
        return dto;
    }

    private UnprocessedMonthDTO sumUnprocessedMonthRows(List<UnprocessedMonthDTO> rows) {
        UnprocessedMonthDTO total = new UnprocessedMonthDTO();
        total.setMonth("Total");
        total.setYearMonth("9999-99");
        BigDecimal claimed = BigDecimal.ZERO;
        BigDecimal processed = BigDecimal.ZERO;
        for (UnprocessedMonthDTO m : rows) {
            if (m.getClaimedAmount() != null) {
                claimed = claimed.add(m.getClaimedAmount());
            }
            if (m.getProcessedAmount() != null) {
                processed = processed.add(m.getProcessedAmount());
            }
        }
        total.setClaimedAmount(claimed);
        total.setProcessedAmount(processed);
        total.setUnprocessedAmount(claimed.subtract(processed));
        return total;
    }

    private List<UnprocessedMonthDTO> calculateUnprocessedMonthBySettlement(Long officeId) {
        List<UnprocessedMonthDTO> monthlyData = new ArrayList<>();
        List<ClaimActivity> allActivities = officeId != null
            ? claimActivityRepository.findByOfficeId(officeId)
            : claimActivityRepository.findAll();
        if (allActivities == null || allActivities.isEmpty()) {
            return monthlyData;
        }
        List<ClaimActivity> latestOnly = retainActivitiesForLatestClaimRowOnly(allActivities);
        Map<String, List<ClaimActivity>> byMonth = new HashMap<>();
        for (ClaimActivity activity : latestOnly) {
            try {
                if (activity.getClaim() == null) {
                    continue;
                }
                String dateStr = activity.getClaim().getSettlementDate();
                if (dateStr == null || dateStr.isEmpty()) {
                    continue;
                }
                LocalDate date = parseDateFromString(dateStr);
                if (date == null) {
                    continue;
                }
                String yearMonth = String.format("%04d-%02d", date.getYear(), date.getMonthValue());
                byMonth.computeIfAbsent(yearMonth, k -> new ArrayList<>()).add(activity);
            } catch (Exception e) {
                log.debug("Unprocessed month: skip activity {}: {}", activity.getId(), e.getMessage());
            }
        }
        for (Map.Entry<String, List<ClaimActivity>> entry : byMonth.entrySet()) {
            String yearMonth = entry.getKey();
            String[] parts = yearMonth.split("-");
            int month = Integer.parseInt(parts[1]);
            UnprocessedMonthDTO row = buildUnprocessedMetricsFromActivities(entry.getValue());
            row.setYearMonth(yearMonth);
            row.setMonth(getMonthAbbreviation(month));
            monthlyData.add(row);
        }
        monthlyData.sort(Comparator.comparing(UnprocessedMonthDTO::getYearMonth));
        if (!monthlyData.isEmpty()) {
            monthlyData.add(sumUnprocessedMonthRows(monthlyData));
        }
        return monthlyData;
    }

    private WriteoffMonthDTO buildWriteoffMetricsFromActivities(List<ClaimActivity> activities) {
        WriteoffMonthDTO dto = new WriteoffMonthDTO();
        if (activities == null || activities.isEmpty()) {
            dto.setProcessedAmount(BigDecimal.ZERO);
            dto.setPaidAmount(BigDecimal.ZERO);
            dto.setWriteoffAmount(BigDecimal.ZERO);
            return dto;
        }
        List<ClaimActivity> filtered = activities.stream()
            .filter(a -> a.getClaim() != null
                && a.getClaim().getSettlementDate() != null
                && !a.getClaim().getSettlementDate().isEmpty())
            .collect(Collectors.toList());

        BigDecimal processedAmount = filtered.stream()
            .filter(activity -> {
                BigDecimal paymentAmount = activity.getPaymentAmount();
                String denialCode = activity.getDenialCode();
                return (paymentAmount != null && paymentAmount.compareTo(BigDecimal.ZERO) > 0)
                    || (denialCode != null && !denialCode.isEmpty());
            })
            .map(ClaimActivity::getNetAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal paidAmount = filtered.stream()
            .map(ClaimActivity::getPaymentAmount)
            .filter(amount -> amount != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        dto.setProcessedAmount(processedAmount);
        dto.setPaidAmount(paidAmount);
        dto.setWriteoffAmount(processedAmount.subtract(paidAmount));
        return dto;
    }

    private WriteoffMonthDTO sumWriteoffMonthRows(List<WriteoffMonthDTO> rows) {
        WriteoffMonthDTO total = new WriteoffMonthDTO();
        total.setMonth("Total");
        total.setYearMonth("9999-99");
        BigDecimal p = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        for (WriteoffMonthDTO m : rows) {
            if (m.getProcessedAmount() != null) {
                p = p.add(m.getProcessedAmount());
            }
            if (m.getPaidAmount() != null) {
                paid = paid.add(m.getPaidAmount());
            }
        }
        total.setProcessedAmount(p);
        total.setPaidAmount(paid);
        total.setWriteoffAmount(p.subtract(paid));
        return total;
    }

    private List<WriteoffMonthDTO> calculateWriteoffMonthBySettlement(Long officeId) {
        List<WriteoffMonthDTO> monthlyData = new ArrayList<>();
        List<ClaimActivity> allActivities = officeId != null
            ? claimActivityRepository.findByOfficeId(officeId)
            : claimActivityRepository.findAll();
        if (allActivities == null || allActivities.isEmpty()) {
            return monthlyData;
        }
        List<ClaimActivity> latestOnly = retainActivitiesForLatestClaimRowOnly(allActivities);
        Map<String, List<ClaimActivity>> byMonth = new HashMap<>();
        for (ClaimActivity activity : latestOnly) {
            try {
                if (activity.getClaim() == null) {
                    continue;
                }
                String dateStr = activity.getClaim().getSettlementDate();
                if (dateStr == null || dateStr.isEmpty()) {
                    continue;
                }
                LocalDate date = parseDateFromString(dateStr);
                if (date == null) {
                    continue;
                }
                String yearMonth = String.format("%04d-%02d", date.getYear(), date.getMonthValue());
                byMonth.computeIfAbsent(yearMonth, k -> new ArrayList<>()).add(activity);
            } catch (Exception e) {
                log.debug("Write-off month: skip activity {}: {}", activity.getId(), e.getMessage());
            }
        }
        for (Map.Entry<String, List<ClaimActivity>> entry : byMonth.entrySet()) {
            String yearMonth = entry.getKey();
            String[] parts = yearMonth.split("-");
            int month = Integer.parseInt(parts[1]);
            WriteoffMonthDTO row = buildWriteoffMetricsFromActivities(entry.getValue());
            row.setYearMonth(yearMonth);
            row.setMonth(getMonthAbbreviation(month));
            monthlyData.add(row);
        }
        monthlyData.sort(Comparator.comparing(WriteoffMonthDTO::getYearMonth));
        if (!monthlyData.isEmpty()) {
            monthlyData.add(sumWriteoffMonthRows(monthlyData));
        }
        return monthlyData;
    }

    private Map<String, String> buildDenialCodeToCategoryMap() {
        Map<String, String> codeToNormalized = new HashMap<>();
        for (DenialCode dc : denialCodeRepository.findAll()) {
            if (dc.getDenialCode() == null || dc.getDenialCode().isEmpty()) {
                continue;
            }
            codeToNormalized.put(dc.getDenialCode(), normalizeDenialCategoryForWriteoff(dc.getDenialType()));
        }
        return codeToNormalized;
    }

    private static String normalizeDenialCategoryForWriteoff(String rawDenialType) {
        if (rawDenialType == null || rawDenialType.isEmpty()) {
            return "Administrative";
        }
        String t = rawDenialType.toLowerCase();
        if (t.contains("medical")) {
            return "Medical";
        }
        if (t.contains("administrative")) {
            return "Administrative";
        }
        if (t.contains("technical")) {
            return "Technical";
        }
        return "Administrative";
    }

    private String resolveWriteoffCategory(ClaimActivity activity, Map<String, String> codeToCategory) {
        String denialCode = activity.getDenialCode();
        if (denialCode != null && !denialCode.isEmpty()) {
            String fromDb = codeToCategory.get(denialCode);
            if (fromDb != null) {
                return fromDb;
            }
            if (MEDICAL_DENIAL_CODES.contains(denialCode)) {
                return "Medical";
            }
            if (TECHNICAL_DENIAL_CODES.contains(denialCode)) {
                return "Technical";
            }
            return "Administrative";
        }
        return "Administrative";
    }

    private static boolean isWriteoffProcessedLine(ClaimActivity activity) {
        BigDecimal paymentAmount = activity.getPaymentAmount();
        String denialCode = activity.getDenialCode();
        return (paymentAmount != null && paymentAmount.compareTo(BigDecimal.ZERO) > 0)
            || (denialCode != null && !denialCode.isEmpty());
    }

    private List<WriteoffCategoryDTO> calculateWriteoffByCategory(Long officeId) {
        List<WriteoffCategoryDTO> out = new ArrayList<>();
        List<ClaimActivity> allActivities = officeId != null
            ? claimActivityRepository.findByOfficeId(officeId)
            : claimActivityRepository.findAll();
        if (allActivities == null || allActivities.isEmpty()) {
            return emptyWriteoffCategoryBreakdown();
        }
        List<ClaimActivity> latestOnly = retainActivitiesForLatestClaimRowOnly(allActivities);
        Map<String, String> codeToCategory = buildDenialCodeToCategoryMap();

        Map<String, BigDecimal> processedByCat = new LinkedHashMap<>();
        Map<String, BigDecimal> paidByCat = new LinkedHashMap<>();
        for (String c : WRITEOFF_CATEGORY_ORDER) {
            processedByCat.put(c, BigDecimal.ZERO);
            paidByCat.put(c, BigDecimal.ZERO);
        }

        for (ClaimActivity activity : latestOnly) {
            if (!isWriteoffProcessedLine(activity)) {
                continue;
            }
            String cat = resolveWriteoffCategory(activity, codeToCategory);
            if (!processedByCat.containsKey(cat)) {
                cat = "Administrative";
            }
            BigDecimal net = activity.getNetAmount() != null ? activity.getNetAmount() : BigDecimal.ZERO;
            BigDecimal pay = activity.getPaymentAmount() != null ? activity.getPaymentAmount() : BigDecimal.ZERO;
            processedByCat.merge(cat, net, BigDecimal::add);
            paidByCat.merge(cat, pay, BigDecimal::add);
        }

        BigDecimal totalProc = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        for (String c : WRITEOFF_CATEGORY_ORDER) {
            BigDecimal p = processedByCat.get(c);
            BigDecimal paid = paidByCat.get(c);
            BigDecimal wo = p.subtract(paid);
            out.add(new WriteoffCategoryDTO(c, p, paid, wo));
            totalProc = totalProc.add(p);
            totalPaid = totalPaid.add(paid);
        }
        out.add(new WriteoffCategoryDTO(
            "Total",
            totalProc,
            totalPaid,
            totalProc.subtract(totalPaid)));
        return out;
    }

    private List<WriteoffCategoryDTO> emptyWriteoffCategoryBreakdown() {
        List<WriteoffCategoryDTO> out = new ArrayList<>();
        for (String c : WRITEOFF_CATEGORY_ORDER) {
            out.add(new WriteoffCategoryDTO(c, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
        }
        out.add(new WriteoffCategoryDTO("Total", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
        return out;
    }
}

