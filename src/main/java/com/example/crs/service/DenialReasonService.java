package com.example.crs.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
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

import com.example.crs.dto.DenialReasonDTO;
import com.example.crs.dto.DenialReasonImportResultDTO;
import com.example.crs.entity.DenialReason;
import com.example.crs.repository.DenialReasonRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class DenialReasonService {

    private final DenialReasonRepository denialReasonRepository;

    public DenialReasonDTO create(DenialReasonDTO dto) {
        if (dto.getDenialCode() != null && denialReasonRepository.existsByDenialCode(dto.getDenialCode())) {
            throw new IllegalArgumentException("Denial reason with code '" + dto.getDenialCode() + "' already exists");
        }
        DenialReason entity = new DenialReason();
        entity.setDenialCode(dto.getDenialCode());
        entity.setDenialReasons(dto.getDenialReasons());
        return toDto(denialReasonRepository.save(entity));
    }

    public DenialReasonDTO update(Long id, DenialReasonDTO dto) {
        DenialReason entity = denialReasonRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Denial reason not found with id: " + id));
        if (dto.getDenialCode() != null
                && !entity.getDenialCode().equals(dto.getDenialCode())
                && denialReasonRepository.existsByDenialCode(dto.getDenialCode())) {
            throw new IllegalArgumentException("Denial reason with code '" + dto.getDenialCode() + "' already exists");
        }
        entity.setDenialCode(dto.getDenialCode());
        entity.setDenialReasons(dto.getDenialReasons());
        return toDto(denialReasonRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<DenialReasonDTO> findAll() {
        return denialReasonRepository.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public DenialReasonDTO findById(Long id) {
        DenialReason entity = denialReasonRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Denial reason not found with id: " + id));
        return toDto(entity);
    }

    @Transactional(readOnly = true)
    public String getDenialReasonByCode(String denialCode) {
        DenialReason entity = denialReasonRepository.findByDenialCode(denialCode)
                .orElseThrow(() -> new IllegalArgumentException("Denial reason not found for code: " + denialCode));
        return entity.getDenialReasons();
    }

    /** Same text as {@code /api/denial-reasons/by-code/{code}} (denial_reasons field); empty when not configured. */
    @Transactional(readOnly = true)
    public Optional<String> findDenialReasonTextByCode(String denialCode) {
        return denialReasonRepository.findByDenialCode(denialCode).map(DenialReason::getDenialReasons);
    }

    /**
     * First column: denial_code, second: denial_reasons. Optional header row skipped.
     * Supports {@code .csv}, {@code .xlsx}, {@code .xls}. Existing codes are updated.
     */
    public DenialReasonImportResultDTO importFromFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }
        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        if (lower.endsWith(".csv")) {
            try {
                return importFromCsv(file);
            } catch (IOException e) {
                throw new IllegalArgumentException("Failed to read CSV file: " + e.getMessage(), e);
            }
        }
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new IllegalArgumentException("Only .csv, .xlsx, or .xls files are supported");
        }
        return importFromExcelWorkbook(file);
    }

    private DenialReasonImportResultDTO importFromCsv(MultipartFile file) throws IOException {
        DenialReasonImportResultDTO result = new DenialReasonImportResultDTO();
        try (InputStreamReader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
                CSVParser parser = CSVFormat.DEFAULT.builder()
                        .setIgnoreEmptyLines(false)
                        .build()
                        .parse(reader)) {
            boolean firstNonEmpty = true;
            for (CSVRecord record : parser) {
                long recordNum = record.getRecordNumber();
                if (record.size() < 2) {
                    String c0 = record.size() > 0 ? stripBom(record.get(0)).trim() : "";
                    if (!c0.isEmpty()) {
                        result.getErrors().add("Row " + recordNum + ": need at least 2 columns");
                        result.setSkipped(result.getSkipped() + 1);
                    }
                    continue;
                }
                String code = stripBom(record.get(0)).trim();
                String reason = record.get(1).trim();
                if (code.isEmpty() && reason.isEmpty()) {
                    continue;
                }
                if (firstNonEmpty) {
                    firstNonEmpty = false;
                    if (looksLikeHeaderCell(code)) {
                        continue;
                    }
                }
                processDataRow(code, reason, (int) recordNum, result);
            }
        }
        return result;
    }

    private DenialReasonImportResultDTO importFromExcelWorkbook(MultipartFile file) {
        DenialReasonImportResultDTO result = new DenialReasonImportResultDTO();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            int firstRow = sheet.getFirstRowNum();
            int lastRow = sheet.getLastRowNum();
            Row headerProbe = sheet.getRow(firstRow);
            if (headerProbe != null && looksLikeHeader(headerProbe, formatter)) {
                firstRow++;
            }
            for (int r = firstRow; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                String code = cellString(formatter, row.getCell(0));
                String reason = cellString(formatter, row.getCell(1));
                if (code.isEmpty() && reason.isEmpty()) {
                    continue;
                }
                int excelRow = r + 1;
                processDataRow(code, reason, excelRow, result);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }
        return result;
    }

    private void processDataRow(String code, String reason, int rowNumber, DenialReasonImportResultDTO result) {
        if (code.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": denial_code is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (reason.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": denial_reasons is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (code.length() > 50) {
            result.getErrors().add("Row " + rowNumber + ": denial_code exceeds 50 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (reason.length() > 2000) {
            result.getErrors().add("Row " + rowNumber + ": denial_reasons exceeds 2000 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        Optional<DenialReason> existing = denialReasonRepository.findByDenialCode(code);
        if (existing.isPresent()) {
            DenialReason e = existing.get();
            e.setDenialReasons(reason);
            denialReasonRepository.save(e);
            result.setUpdated(result.getUpdated() + 1);
        } else {
            DenialReason entity = new DenialReason();
            entity.setDenialCode(code);
            entity.setDenialReasons(reason);
            denialReasonRepository.save(entity);
            result.setInserted(result.getInserted() + 1);
        }
    }

    private static boolean looksLikeHeader(Row row, DataFormatter formatter) {
        String a = cellString(formatter, row.getCell(0)).toLowerCase();
        return looksLikeHeaderCell(a);
    }

    private static boolean looksLikeHeaderCell(String a) {
        if (a == null || a.isEmpty()) {
            return false;
        }
        String lc = stripBom(a).trim().toLowerCase();
        return lc.contains("denial_code") || lc.equals("code") || lc.contains("denial code");
    }

    private static String stripBom(String s) {
        if (s != null && !s.isEmpty() && s.charAt(0) == '\uFEFF') {
            return s.substring(1);
        }
        return s;
    }

    private static String cellString(DataFormatter formatter, Cell cell) {
        if (cell == null) {
            return "";
        }
        String s = formatter.formatCellValue(cell);
        return s == null ? "" : s.trim();
    }

    private DenialReasonDTO toDto(DenialReason entity) {
        return new DenialReasonDTO(entity.getId(), entity.getDenialCode(), entity.getDenialReasons());
    }
}
