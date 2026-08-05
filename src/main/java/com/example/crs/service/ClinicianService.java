package com.example.crs.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.crs.dto.ClinicianDTO;
import com.example.crs.dto.ClinicianImportResultDTO;
import com.example.crs.dto.ClinicianSummaryDTO;
import com.example.crs.dto.ClinicianDenialRRSummaryDTO;
import com.example.crs.dto.ClinicianDenialSummaryDTO;
import com.example.crs.entity.Clinician;
import com.example.crs.entity.ClaimActivity;
import com.example.crs.entity.Department;
import com.example.crs.entity.DenialCode;
import com.example.crs.repository.ClinicianRepository;
import com.example.crs.repository.ClaimActivityRepository;
import com.example.crs.repository.DepartmentRepository;
import com.example.crs.repository.DenialCodeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class ClinicianService {
    
    private final ClinicianRepository clinicianRepository;
    private final DepartmentRepository departmentRepository;
    private final ClaimActivityRepository claimActivityRepository;
    private final DenialCodeRepository denialCodeRepository;
    
    public ClinicianDTO createClinician(ClinicianDTO clinicianDTO) {
        Clinician clinician = new Clinician();
        clinician.setClinicianno(clinicianDTO.getClinicianno());
        clinician.setClinicianName(clinicianDTO.getClinicianName());
        clinician.setDoctorNameAsPerHeartbeat(clinicianDTO.getDoctorNameAsPerHeartbeat());
        
        // Set department if provided
        if (clinicianDTO.getDepartmentId() != null) {
            Department department = departmentRepository.findById(clinicianDTO.getDepartmentId())
                    .orElseThrow(() -> new IllegalArgumentException("Department not found with id: " + clinicianDTO.getDepartmentId()));
            clinician.setDepartment(department);
        }
        
        Clinician savedClinician = clinicianRepository.save(clinician);
        return convertToDTO(savedClinician);
    }
    
    @Transactional(readOnly = true)
    public List<ClinicianDTO> getAllClinicians() {
        return clinicianRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public ClinicianDTO getClinicianById(Long id) {
        Clinician clinician = clinicianRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Clinician not found with id: " + id));
        return convertToDTO(clinician);
    }
    
    public ClinicianDTO updateClinician(Long id, ClinicianDTO clinicianDTO) {
        Clinician clinician = clinicianRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Clinician not found with id: " + id));
        
        clinician.setClinicianno(clinicianDTO.getClinicianno());
        clinician.setClinicianName(clinicianDTO.getClinicianName());
        clinician.setDoctorNameAsPerHeartbeat(clinicianDTO.getDoctorNameAsPerHeartbeat());
        
        // Update department if provided
        if (clinicianDTO.getDepartmentId() != null) {
            Department department = departmentRepository.findById(clinicianDTO.getDepartmentId())
                    .orElseThrow(() -> new IllegalArgumentException("Department not found with id: " + clinicianDTO.getDepartmentId()));
            clinician.setDepartment(department);
        } else {
            clinician.setDepartment(null);
        }
        
        Clinician updatedClinician = clinicianRepository.save(clinician);
        return convertToDTO(updatedClinician);
    }

    /**
     * Columns: clinicianno, clinician_name, doctor_name_as_per_heartbeat, department_id.
     * Optional header row. {@code .csv}, {@code .xlsx}, {@code .xls}. Upsert by {@code clinicianno}.
     */
    public ClinicianImportResultDTO importFromFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }
        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        if (lower.endsWith(".csv")) {
            try {
                return importCliniciansFromCsv(file);
            } catch (IOException e) {
                throw new IllegalArgumentException("Failed to read CSV file: " + e.getMessage(), e);
            }
        }
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new IllegalArgumentException("Only .csv, .xlsx, or .xls files are supported");
        }
        return importCliniciansFromExcel(file);
    }

    private ClinicianImportResultDTO importCliniciansFromCsv(MultipartFile file) throws IOException {
        ClinicianImportResultDTO result = new ClinicianImportResultDTO();
        try (InputStreamReader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
                CSVParser parser = CSVFormat.DEFAULT.builder()
                        .setIgnoreEmptyLines(false)
                        .build()
                        .parse(reader)) {
            boolean firstNonEmpty = true;
            for (CSVRecord record : parser) {
                long recordNum = record.getRecordNumber();
                String clinicianno = csvCell(record, 0);
                String clinicianName = csvCell(record, 1);
                String doctorName = csvCell(record, 2);
                String deptRaw = csvCell(record, 3);
                if (rowAllEmpty(clinicianno, clinicianName, doctorName, deptRaw)) {
                    continue;
                }
                if (firstNonEmpty) {
                    firstNonEmpty = false;
                    if (looksLikeClinicianHeader(clinicianno)) {
                        continue;
                    }
                }
                processClinicianRow(clinicianno, clinicianName, doctorName, deptRaw, (int) recordNum, result);
            }
        }
        return result;
    }

    private ClinicianImportResultDTO importCliniciansFromExcel(MultipartFile file) {
        ClinicianImportResultDTO result = new ClinicianImportResultDTO();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            int firstRow = sheet.getFirstRowNum();
            int lastRow = sheet.getLastRowNum();
            Row headerProbe = sheet.getRow(firstRow);
            if (headerProbe != null && looksLikeClinicianHeaderRow(headerProbe, formatter)) {
                firstRow++;
            }
            for (int r = firstRow; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                String clinicianno = cellString(formatter, row.getCell(0));
                String clinicianName = cellString(formatter, row.getCell(1));
                String doctorName = cellString(formatter, row.getCell(2));
                String deptRaw = cellString(formatter, row.getCell(3));
                if (rowAllEmpty(clinicianno, clinicianName, doctorName, deptRaw)) {
                    continue;
                }
                processClinicianRow(clinicianno, clinicianName, doctorName, deptRaw, r + 1, result);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }
        return result;
    }

    private void processClinicianRow(String cliniciannoRaw, String clinicianNameRaw, String doctorNameRaw,
            String deptRaw, int rowNumber, ClinicianImportResultDTO result) {
        String clinicianno = cliniciannoRaw == null ? "" : cliniciannoRaw.trim();
        if (clinicianno.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": clinicianno is required");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (clinicianno.length() > 50) {
            result.getErrors().add("Row " + rowNumber + ": clinicianno exceeds 50 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        String clinicianName = emptyToNull(clinicianNameRaw);
        String doctorName = emptyToNull(doctorNameRaw);
        if (clinicianName != null && clinicianName.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": clinician_name exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (doctorName != null && doctorName.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": doctor_name_as_per_heartbeat exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        Long departmentId = null;
        String deptTrim = deptRaw == null ? "" : deptRaw.trim();
        if (!deptTrim.isEmpty()) {
            try {
                departmentId = Long.parseLong(deptTrim);
            } catch (NumberFormatException e) {
                result.getErrors().add("Row " + rowNumber + ": department_id is not a valid integer");
                result.setSkipped(result.getSkipped() + 1);
                return;
            }
        }
        Department department = null;
        if (departmentId != null) {
            Optional<Department> dep = departmentRepository.findById(departmentId);
            if (dep.isEmpty()) {
                result.getErrors().add("Row " + rowNumber + ": Department not found with id: " + departmentId);
                result.setSkipped(result.getSkipped() + 1);
                return;
            }
            department = dep.get();
        }
        Optional<Clinician> existing = clinicianRepository.findByClinicianno(clinicianno);
        if (existing.isPresent()) {
            Clinician c = existing.get();
            c.setClinicianName(clinicianName);
            c.setDoctorNameAsPerHeartbeat(doctorName);
            c.setDepartment(department);
            clinicianRepository.save(c);
            result.setUpdated(result.getUpdated() + 1);
        } else {
            Clinician c = new Clinician();
            c.setClinicianno(clinicianno);
            c.setClinicianName(clinicianName);
            c.setDoctorNameAsPerHeartbeat(doctorName);
            c.setDepartment(department);
            clinicianRepository.save(c);
            result.setInserted(result.getInserted() + 1);
        }
    }

    private static boolean rowAllEmpty(String a, String b, String c, String d) {
        return emptyToNull(a) == null && emptyToNull(b) == null && emptyToNull(c) == null && emptyToNull(d) == null;
    }

    private static String emptyToNull(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        return s.trim();
    }

    private static String csvCell(CSVRecord record, int index) {
        if (record.size() <= index) {
            return "";
        }
        String v = record.get(index);
        if (index == 0 && v != null) {
            v = stripBom(v);
        }
        return v == null ? "" : v.trim();
    }

    private static String stripBom(String s) {
        if (s != null && !s.isEmpty() && s.charAt(0) == '\uFEFF') {
            return s.substring(1);
        }
        return s;
    }

    private static boolean looksLikeClinicianHeader(String c0) {
        if (c0 == null || c0.isEmpty()) {
            return false;
        }
        String lc = stripBom(c0).trim().toLowerCase();
        return lc.contains("clinicianno") || lc.contains("clinician no") || lc.equals("clinician_no");
    }

    private static boolean looksLikeClinicianHeaderRow(Row row, DataFormatter formatter) {
        return looksLikeClinicianHeader(cellString(formatter, row.getCell(0)));
    }

    private static String cellString(DataFormatter formatter, Cell cell) {
        if (cell == null) {
            return "";
        }
        String s = formatter.formatCellValue(cell);
        return s == null ? "" : s.trim();
    }

    @Transactional(readOnly = true)
    public List<ClinicianSummaryDTO> getAllClinicianSummaries() {
        // Group all claim activities by clinician_id
        List<ClaimActivity> allActivities = claimActivityRepository.findAll();

        java.util.Map<String, List<ClaimActivity>> byClinicianId = allActivities.stream()
                .filter(a -> a.getClinicianId() != null && !a.getClinicianId().isEmpty())
                .collect(Collectors.groupingBy(ClaimActivity::getClinicianId));

        return byClinicianId.entrySet().stream()
                .map(entry -> buildSummaryForClinician(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ClinicianSummaryDTO> getAllClinicianSummariesByOffice(Long officeId) {
        List<ClaimActivity> allActivities = claimActivityRepository.findByOfficeId(officeId);

        Map<String, List<ClaimActivity>> byClinicianId = allActivities.stream()
                .filter(a -> a.getClinicianId() != null && !a.getClinicianId().isEmpty())
                .collect(Collectors.groupingBy(ClaimActivity::getClinicianId));

        return byClinicianId.entrySet().stream()
                .map(entry -> buildSummaryForClinician(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    private ClinicianSummaryDTO buildSummaryForClinician(String clinicianId, List<ClaimActivity> activities) {
        BigDecimal claimedAmount = activities.stream()
                .map(ClaimActivity::getNetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal denialAmount = activities.stream()
                .filter(activity -> activity.getDenialCode() != null && !activity.getDenialCode().isEmpty())
                .map(ClaimActivity::getNetAmount)
                .filter(amount -> amount != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal denialPercentage = BigDecimal.ZERO;
        if (claimedAmount.compareTo(BigDecimal.ZERO) > 0) {
            denialPercentage = denialAmount
                    .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"));
        }

        ClinicianSummaryDTO dto = new ClinicianSummaryDTO();
        dto.setClinicianId(clinicianId);
        dto.setClaimedAmount(claimedAmount);
        dto.setDenialAmount(denialAmount);
        dto.setDenialPercentage(denialPercentage);

        // Map clinician meta only if clinician id is mapped with clinician master
        clinicianRepository.findByClinicianno(clinicianId).ifPresent(clinician -> {
            dto.setClinicianName(clinician.getClinicianName());
            dto.setDoctorNameAsPerHeartbeat(clinician.getDoctorNameAsPerHeartbeat());
            dto.setDepartmentName(
                    clinician.getDepartment() != null ? clinician.getDepartment().getDepartmentName() : null
            );
        });

        return dto;
    }

    /**
     * Denial-type-wise clinician summary.
     * For each clinician_id and each denial_type (Technical / Medical / Administrative or Other),
     * calculates:
     *  - claimed_amount: SUM(net_amount) of all activities for that clinician_id
     *  - denial_amount:  SUM(net_amount) where activity.denial_code maps to that denial_type
     *  - denial_percentage: denial_amount / claimed_amount * 100
     *
     * Clinician meta (name, doctor_name_as_per_heartbeat, department_name) is filled only if
     * clinician_id is mapped to a clinician master via Clinician.clinicianno; otherwise left null.
     */
    @Transactional(readOnly = true)
    public List<ClinicianDenialSummaryDTO> getClinicianDenialSummaries() {
        List<ClaimActivity> allActivities = claimActivityRepository.findAll();
        return buildClinicianDenialSummaries(allActivities);
    }

    @Transactional(readOnly = true)
    public List<ClinicianDenialSummaryDTO> getClinicianDenialSummariesByOffice(Long officeId) {
        List<ClaimActivity> officeActivities = claimActivityRepository.findByOfficeId(officeId);
        return buildClinicianDenialSummaries(officeActivities);
    }
    
    @Transactional(readOnly = true)
    public java.util.Map<String, String> getClinicianDetailsByClinicianno(String clinicianno) {
        Clinician clinician = clinicianRepository.findByClinicianno(clinicianno)
                .orElseThrow(() -> new IllegalArgumentException("Clinician not found with clinicianno: " + clinicianno));
        
        java.util.Map<String, String> details = new java.util.HashMap<>();
        details.put("clinician_name", clinician.getClinicianName());
        details.put("doctor_name_as_per_heartbeat", clinician.getDoctorNameAsPerHeartbeat());
        details.put("department_name", clinician.getDepartment() != null ? clinician.getDepartment().getDepartmentName() : null);
        
        return details;
    }

    /**
     * Per-clinician denial metrics:
     * - net_amount: SUM(net_amount) for all activities by clinician_id
     * - unprocessed_amount: net_amount - SUM(net_amount where payment_amount > 0 OR denial_code exists)
     * - initial_rejected/current_rejected: first/latest (by created_at) rejected activity per claim_id
     * - rr_percentage: (medical denials - current medical denied) / net_amount * 100
     * - medical_denials: current rejected amount where denial_type is Medical
     */
    @Transactional(readOnly = true)
    public List<ClinicianDenialRRSummaryDTO> getClinicianDenialRrSummaries() {
        List<ClaimActivity> allActivities = claimActivityRepository.findAll();
        return buildClinicianDenialRrSummaries(allActivities);
    }

    @Transactional(readOnly = true)
    public List<ClinicianDenialRRSummaryDTO> getClinicianDenialRrSummariesByOffice(Long officeId) {
        List<ClaimActivity> officeActivities = claimActivityRepository.findByOfficeId(officeId);
        return buildClinicianDenialRrSummaries(officeActivities);
    }

    private List<ClinicianDenialSummaryDTO> buildClinicianDenialSummaries(List<ClaimActivity> allActivities) {
        if (allActivities.isEmpty()) {
            return List.of();
        }

        Map<String, String> codeToType = new HashMap<>();
        for (DenialCode dc : denialCodeRepository.findAll()) {
            if (dc.getDenialCode() != null && !dc.getDenialCode().isEmpty()
                    && dc.getDenialType() != null && !dc.getDenialType().isEmpty()) {
                codeToType.put(dc.getDenialCode(), dc.getDenialType());
            }
        }

        Map<String, List<ClaimActivity>> byClinicianId = allActivities.stream()
                .filter(a -> a.getClinicianId() != null && !a.getClinicianId().isEmpty())
                .collect(Collectors.groupingBy(ClaimActivity::getClinicianId));

        List<ClinicianDenialSummaryDTO> result = new ArrayList<>();

        byClinicianId.forEach((clinicianId, activities) -> {
            BigDecimal claimedAmount = activities.stream()
                    .map(ClaimActivity::getNetAmount)
                    .filter(amount -> amount != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (claimedAmount.compareTo(BigDecimal.ZERO) <= 0) {
                return;
            }

            Map<String, BigDecimal> denialAmountByType = new HashMap<>();

            for (ClaimActivity activity : activities) {
                String denialCode = activity.getDenialCode();
                if (denialCode == null || denialCode.isEmpty()) {
                    continue;
                }
                String denialType = codeToType.get(denialCode);
                if (denialType == null || denialType.isEmpty()) {
                    continue;
                }
                BigDecimal net = activity.getNetAmount();
                if (net == null) {
                    continue;
                }
                denialAmountByType.merge(denialType, net, BigDecimal::add);
            }

            if (denialAmountByType.isEmpty()) {
                return;
            }

            Clinician[] holder = new Clinician[1];
            clinicianRepository.findByClinicianno(clinicianId).ifPresent(c -> holder[0] = c);

            denialAmountByType.forEach((denialType, denialAmount) -> {
                if (denialAmount == null || denialAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    return;
                }

                BigDecimal denialPercentage = denialAmount
                        .divide(claimedAmount, 2, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"));

                ClinicianDenialSummaryDTO dto = new ClinicianDenialSummaryDTO();
                dto.setDenialType(denialType);
                dto.setClinicianId(clinicianId);
                dto.setClaimedAmount(claimedAmount);
                dto.setDenialAmount(denialAmount);
                dto.setDenialPercentage(denialPercentage);

                if (holder[0] != null) {
                    dto.setClinicianName(holder[0].getClinicianName());
                    dto.setDoctorNameAsPerHeartbeat(holder[0].getDoctorNameAsPerHeartbeat());
                    dto.setDepartmentName(
                            holder[0].getDepartment() != null ? holder[0].getDepartment().getDepartmentName() : null
                    );
                }

                result.add(dto);
            });
        });

        return result;
    }

    private List<ClinicianDenialRRSummaryDTO> buildClinicianDenialRrSummaries(List<ClaimActivity> allActivities) {
        if (allActivities == null || allActivities.isEmpty()) {
            return List.of();
        }

        // denial_code -> normalized denial_type (Medical/Technical/Administrative/Other)
        Map<String, String> codeToNormalizedType = new HashMap<>();
        for (DenialCode dc : denialCodeRepository.findAll()) {
            if (dc.getDenialCode() == null || dc.getDenialCode().isEmpty()) {
                continue;
            }
            String denialType = normalizeDenialCategory(dc.getDenialType());
            codeToNormalizedType.put(dc.getDenialCode(), denialType);
        }

        // Group activities by clinician_id (string stored on claim_activities)
        Map<String, List<ClaimActivity>> byClinicianId = allActivities.stream()
                .filter(a -> a.getClinicianId() != null && !a.getClinicianId().isEmpty())
                .collect(Collectors.groupingBy(ClaimActivity::getClinicianId));

        List<ClinicianDenialRRSummaryDTO> result = new ArrayList<>();

        byClinicianId.forEach((clinicianId, activities) -> {
            if (activities == null || activities.isEmpty()) {
                return;
            }

            BigDecimal netAmount = activities.stream()
                    .map(ClaimActivity::getNetAmount)
                    .filter(a -> a != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal processedAmount = activities.stream()
                    .filter(activity -> {
                        BigDecimal payment = activity.getPaymentAmount();
                        String denialCode = activity.getDenialCode();
                        boolean hasDenialCode = denialCode != null && !denialCode.isEmpty();
                        return (payment != null && payment.compareTo(BigDecimal.ZERO) > 0) || hasDenialCode;
                    })
                    .map(ClaimActivity::getNetAmount)
                    .filter(a -> a != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal unprocessedAmount = netAmount.subtract(processedAmount);

            // initial/current rejected are based on per-claim first/latest rejected activity
            Map<String, ClaimActivity> firstRejectedByClaim = new HashMap<>();
            Map<String, ClaimActivity> latestRejectedByClaim = new HashMap<>();

            for (ClaimActivity activity : activities) {
                String denialCode = activity.getDenialCode();
                if (denialCode == null || denialCode.isEmpty()) {
                    continue; // only consider rejected rows for initial/current rejected
                }
                if (activity.getClaim() == null || activity.getClaim().getClaimId() == null) {
                    continue;
                }

                String claimId = activity.getClaim().getClaimId();
                LocalDateTime createdAt = activity.getCreatedAt();

                // first
                ClaimActivity existingFirst = firstRejectedByClaim.get(claimId);
                if (existingFirst == null) {
                    firstRejectedByClaim.put(claimId, activity);
                } else {
                    LocalDateTime existingTime = existingFirst.getCreatedAt();
                    if ((createdAt != null && existingTime == null) ||
                            (createdAt != null && existingTime != null && createdAt.isBefore(existingTime))) {
                        firstRejectedByClaim.put(claimId, activity);
                    }
                }

                // latest
                ClaimActivity existingLatest = latestRejectedByClaim.get(claimId);
                if (existingLatest == null) {
                    latestRejectedByClaim.put(claimId, activity);
                } else {
                    LocalDateTime existingTime = existingLatest.getCreatedAt();
                    if ((createdAt != null && existingTime == null) ||
                            (createdAt != null && existingTime != null && createdAt.isAfter(existingTime))) {
                        latestRejectedByClaim.put(claimId, activity);
                    }
                }
            }

            BigDecimal initialRejected = firstRejectedByClaim.values().stream()
                    .map(ClaimActivity::getNetAmount)
                    .filter(a -> a != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal currentRejected = latestRejectedByClaim.values().stream()
                    .map(ClaimActivity::getNetAmount)
                    .filter(a -> a != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            // Medical denials from current rejected set
            BigDecimal medicalDenials = latestRejectedByClaim.values().stream()
                    .filter(a -> a.getDenialCode() != null && !a.getDenialCode().isEmpty())
                    .filter(a -> codeToNormalizedType.getOrDefault(a.getDenialCode(), "Other").equals("Medical"))
                    .map(ClaimActivity::getNetAmount)
                    .filter(a -> a != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal rrPercentage = netAmount.compareTo(BigDecimal.ZERO) > 0
                    ? medicalDenials.divide(netAmount, 2, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"))
                    : BigDecimal.ZERO;

            ClinicianDenialRRSummaryDTO dto = new ClinicianDenialRRSummaryDTO();
            dto.setClinicianId(clinicianId);
            dto.setNetAmount(netAmount);
            dto.setUnprocessedAmount(unprocessedAmount);
            dto.setInitialRejected(initialRejected);
            dto.setCurrentRejected(currentRejected);
            dto.setRrPercentage(rrPercentage);
            dto.setMedicalDenials(medicalDenials);

            // clinician meta (optional)
            clinicianRepository.findByClinicianno(clinicianId).ifPresent(c -> dto.setClinicianName(c.getClinicianName()));

            result.add(dto);
        });

        return result;
    }

    private String normalizeDenialCategory(String rawDenialType) {
        if (rawDenialType == null || rawDenialType.isEmpty()) {
            return "Other";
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
        return "Other";
    }
    
    private ClinicianDTO convertToDTO(Clinician clinician) {
        ClinicianDTO dto = new ClinicianDTO();
        dto.setClinicianId(clinician.getClinicianId());
        dto.setClinicianno(clinician.getClinicianno());
        dto.setClinicianName(clinician.getClinicianName());
        dto.setDoctorNameAsPerHeartbeat(clinician.getDoctorNameAsPerHeartbeat());
        
        if (clinician.getDepartment() != null) {
            dto.setDepartmentId(clinician.getDepartment().getDepartmentId());
            dto.setDepartmentName(clinician.getDepartment().getDepartmentName());
        }
        
        return dto;
    }
}

