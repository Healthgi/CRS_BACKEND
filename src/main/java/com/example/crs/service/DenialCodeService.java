package com.example.crs.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.crs.dto.DenialCodeDTO;
import com.example.crs.dto.DenialCodeImportResultDTO;
import com.example.crs.entity.DenialCode;
import com.example.crs.repository.DenialCodeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class DenialCodeService {
    
    private final DenialCodeRepository denialCodeRepository;
    
    public DenialCodeDTO createDenialCode(DenialCodeDTO denialCodeDTO) {
        if (denialCodeDTO.getDenialCode() != null && 
            denialCodeRepository.existsByDenialCode(denialCodeDTO.getDenialCode())) {
            throw new IllegalArgumentException("Denial code with code '" + denialCodeDTO.getDenialCode() + "' already exists");
        }
        
        DenialCode denialCode = new DenialCode();
        denialCode.setDenialCode(denialCodeDTO.getDenialCode());
        denialCode.setDenialType(denialCodeDTO.getDenialType());
        denialCode.setDenialCategory(denialCodeDTO.getDenialCategory());
        denialCode.setCategory(denialCodeDTO.getCategory());
        DenialCode savedDenialCode = denialCodeRepository.save(denialCode);
        return convertToDTO(savedDenialCode);
    }
    
    @Transactional(readOnly = true)
    public List<DenialCodeDTO> getAllDenialCodes() {
        return denialCodeRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public DenialCodeDTO getDenialCodeById(Long id) {
        DenialCode denialCode = denialCodeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Denial code not found with id: " + id));
        return convertToDTO(denialCode);
    }
    
    public DenialCodeDTO updateDenialCode(Long id, DenialCodeDTO denialCodeDTO) {
        DenialCode denialCode = denialCodeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Denial code not found with id: " + id));
        
        if (denialCodeDTO.getDenialCode() != null && 
            !denialCode.getDenialCode().equals(denialCodeDTO.getDenialCode()) && 
            denialCodeRepository.existsByDenialCode(denialCodeDTO.getDenialCode())) {
            throw new IllegalArgumentException("Denial code with code '" + denialCodeDTO.getDenialCode() + "' already exists");
        }
        
        denialCode.setDenialCode(denialCodeDTO.getDenialCode());
        denialCode.setDenialType(denialCodeDTO.getDenialType());
        denialCode.setDenialCategory(denialCodeDTO.getDenialCategory());
        denialCode.setCategory(denialCodeDTO.getCategory());
        DenialCode updatedDenialCode = denialCodeRepository.save(denialCode);
        return convertToDTO(updatedDenialCode);
    }
    
    @Transactional(readOnly = true)
    public DenialCodeDTO getDenialCodeDetailsByDenialCode(String denialCode) {
        DenialCode denial = denialCodeRepository.findByDenialCode(denialCode)
                .orElseThrow(() -> new IllegalArgumentException("Denial code not found with code: " + denialCode));
        return convertToDTO(denial);
    }

    /**
     * First 4 columns: denial_code, denial_type, denial_category, category.
     * Optional header row is skipped. Supports .xlsx and .xls.
     * Existing denial_code rows are updated.
     */
    public DenialCodeImportResultDTO importFromExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }

        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new IllegalArgumentException("Only .xlsx or .xls files are supported");
        }

        DenialCodeImportResultDTO result = new DenialCodeImportResultDTO();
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

                String denialCode = cellString(formatter, row.getCell(0));
                String denialType = cellString(formatter, row.getCell(1));
                String denialCategory = cellString(formatter, row.getCell(2));
                String category = cellString(formatter, row.getCell(3));

                if (denialCode.isEmpty() && denialType.isEmpty() && denialCategory.isEmpty() && category.isEmpty()) {
                    continue;
                }
                if (isLikelyHeaderRow(denialCode, denialType, denialCategory, category)) {
                    continue;
                }

                processDataRow(denialCode, denialType, denialCategory, category, r + 1, result);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        return result;
    }

    private void processDataRow(
            String denialCode,
            String denialType,
            String denialCategory,
            String category,
            int rowNumber,
            DenialCodeImportResultDTO result) {
        if (denialCode.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": denial_code is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (denialType.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": denial_type is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (denialCategory.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": denial_category is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (category.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": category is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (denialCode.length() > 50) {
            result.getErrors().add("Row " + rowNumber + ": denial_code exceeds 50 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (denialType.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": denial_type exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (denialCategory.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": denial_category exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (category.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": category exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }

        DenialCode entity = denialCodeRepository.findByDenialCode(denialCode).orElse(null);
        if (entity == null) {
            DenialCode newEntity = new DenialCode();
            newEntity.setDenialCode(denialCode);
            newEntity.setDenialType(denialType);
            newEntity.setDenialCategory(denialCategory);
            newEntity.setCategory(category);
            denialCodeRepository.save(newEntity);
            result.setInserted(result.getInserted() + 1);
            return;
        }

        entity.setDenialType(denialType);
        entity.setDenialCategory(denialCategory);
        entity.setCategory(category);
        denialCodeRepository.save(entity);
        result.setUpdated(result.getUpdated() + 1);
    }

    private static boolean looksLikeHeader(Row row, DataFormatter formatter) {
        String a = cellString(formatter, row.getCell(0));
        String b = cellString(formatter, row.getCell(1));
        String c = cellString(formatter, row.getCell(2));
        String d = cellString(formatter, row.getCell(3));
        return isLikelyHeaderRow(a, b, c, d);
    }

    private static boolean isLikelyHeaderRow(
            String denialCode,
            String denialType,
            String denialCategory,
            String category) {
        String a = denialCode.trim().toLowerCase();
        String b = denialType.trim().toLowerCase();
        String c = denialCategory.trim().toLowerCase();
        String d = category.trim().toLowerCase();
        if (a.isEmpty() && b.isEmpty() && c.isEmpty() && d.isEmpty()) {
            return false;
        }
        if (a.contains("denial_code") || a.contains("denial code")) {
            return true;
        }
        if ("code".equals(a) && ("type".equals(b) || b.contains("denial_type"))) {
            return true;
        }
        if ("denial".equals(a) && ("type".equals(b) || "category".equals(c) || "category".equals(d))) {
            return true;
        }
        if ("category".equals(d) && (c.contains("denial") || "denial_category".equals(c) || "denial category".equals(c))) {
            return true;
        }
        return false;
    }

    private static String cellString(DataFormatter formatter, Cell cell) {
        if (cell == null) {
            return "";
        }
        String value = formatter.formatCellValue(cell);
        return value == null ? "" : value.trim();
    }
    
    private DenialCodeDTO convertToDTO(DenialCode denialCode) {
        return new DenialCodeDTO(
                denialCode.getDenialId(),
                denialCode.getDenialCode(),
                denialCode.getDenialType(),
                denialCode.getDenialCategory(),
                denialCode.getCategory());
    }
}
