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

import com.example.crs.dto.CptCodeCategoryDTO;
import com.example.crs.dto.CptCodeCategoryImportResultDTO;
import com.example.crs.entity.CptCodeCategory;
import com.example.crs.repository.CptCodeCategoryRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class CptCodeCategoryService {

    private final CptCodeCategoryRepository cptCodeCategoryRepository;

    public CptCodeCategoryDTO create(CptCodeCategoryDTO dto) {
        if (dto.getCptCode() != null && cptCodeCategoryRepository.existsByCptCode(dto.getCptCode())) {
            throw new IllegalArgumentException("CPT code '" + dto.getCptCode() + "' already exists");
        }

        CptCodeCategory entity = new CptCodeCategory();
        entity.setCptCode(dto.getCptCode());
        entity.setCptCategory(dto.getCptCategory());
        return toDto(cptCodeCategoryRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<CptCodeCategoryDTO> findAll() {
        return cptCodeCategoryRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public CptCodeCategoryDTO update(Long tableId, CptCodeCategoryDTO dto) {
        CptCodeCategory entity = cptCodeCategoryRepository.findById(tableId)
                .orElseThrow(() -> new IllegalArgumentException("CPT mapping not found with table_id: " + tableId));

        if (dto.getCptCode() != null
                && !dto.getCptCode().equals(entity.getCptCode())
                && cptCodeCategoryRepository.existsByCptCode(dto.getCptCode())) {
            throw new IllegalArgumentException("CPT code '" + dto.getCptCode() + "' already exists");
        }

        entity.setCptCode(dto.getCptCode());
        entity.setCptCategory(dto.getCptCategory());
        return toDto(cptCodeCategoryRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public CptCodeCategoryDTO findByCode(String cptCode) {
        CptCodeCategory entity = cptCodeCategoryRepository.findByCptCode(cptCode)
                .orElseThrow(() -> new IllegalArgumentException("CPT mapping not found for code: " + cptCode));
        return toDto(entity);
    }

    /**
     * First column: cpt_code, second: cpt_category. Optional header row is skipped.
     * Supports .xlsx and .xls. Existing CPT codes are updated.
     */
    public CptCodeCategoryImportResultDTO importFromExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }

        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new IllegalArgumentException("Only .xlsx or .xls files are supported");
        }

        CptCodeCategoryImportResultDTO result = new CptCodeCategoryImportResultDTO();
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

                String cptCode = cellString(formatter, row.getCell(0));
                String cptCategory = cellString(formatter, row.getCell(1));
                if (cptCode.isEmpty() && cptCategory.isEmpty()) {
                    continue;
                }
                if (isLikelyHeaderRow(cptCode, cptCategory)) {
                    continue;
                }

                processDataRow(cptCode, cptCategory, r + 1, result);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        return result;
    }

    private void processDataRow(String cptCode, String cptCategory, int rowNumber, CptCodeCategoryImportResultDTO result) {
        if (cptCode.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": cpt_code is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (cptCategory.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": cpt_category is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (cptCode.length() > 50) {
            result.getErrors().add("Row " + rowNumber + ": cpt_code exceeds 50 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (cptCategory.length() > 255) {
            result.getErrors().add("Row " + rowNumber + ": cpt_category exceeds 255 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }

        CptCodeCategory entity = cptCodeCategoryRepository.findByCptCode(cptCode).orElse(null);
        if (entity == null) {
            CptCodeCategory newEntity = new CptCodeCategory();
            newEntity.setCptCode(cptCode);
            newEntity.setCptCategory(cptCategory);
            cptCodeCategoryRepository.save(newEntity);
            result.setInserted(result.getInserted() + 1);
            return;
        }

        entity.setCptCategory(cptCategory);
        cptCodeCategoryRepository.save(entity);
        result.setUpdated(result.getUpdated() + 1);
    }

    private static boolean looksLikeHeader(Row row, DataFormatter formatter) {
        String a = cellString(formatter, row.getCell(0));
        String b = cellString(formatter, row.getCell(1));
        return isLikelyHeaderRow(a, b);
    }

    /**
     * Matches common sheet titles e.g. {@code cpt | category}, {@code CPT Code | Category}, etc.
     * Skipped silently (not counted as insert/update/error).
     */
    private static boolean isLikelyHeaderRow(String cptCode, String cptCategory) {
        String a = cptCode.trim().toLowerCase();
        String b = cptCategory.trim().toLowerCase();
        if (a.isEmpty() && b.isEmpty()) {
            return false;
        }
        // Short Excel headers: "cpt" | "category"
        if ("cpt".equals(a) && (b.equals("category") || b.startsWith("category ") || b.contains("cpt_category"))) {
            return true;
        }
        if (("cpt".equals(a) || "code".equals(a)) && b.equals("category")) {
            return true;
        }
        if (a.contains("cpt_code") || a.contains("cpt code")) {
            return true;
        }
        if (a.equals("procedure") && b.contains("category")) {
            return true;
        }
        if (a.equals("code") && (b.contains("category") || b.equals("description"))) {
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

    private CptCodeCategoryDTO toDto(CptCodeCategory entity) {
        return new CptCodeCategoryDTO(entity.getTableId(), entity.getCptCode(), entity.getCptCategory());
    }
}
