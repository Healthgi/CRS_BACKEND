package com.example.crs.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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

import com.example.crs.dto.DepartmentDTO;
import com.example.crs.dto.DepartmentImportResultDTO;
import com.example.crs.entity.Department;
import com.example.crs.repository.DepartmentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class DepartmentService {
    
    private final DepartmentRepository departmentRepository;
    
    /**
     * Column A / col1 = department_name. Optional header row. {@code .csv}, {@code .xlsx}, {@code .xls}.
     * Skips rows whose name already exists in the database.
     */
    public DepartmentImportResultDTO importFromFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }
        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        if (lower.endsWith(".csv")) {
            try {
                return importDepartmentsFromCsv(file);
            } catch (IOException e) {
                throw new IllegalArgumentException("Failed to read CSV file: " + e.getMessage(), e);
            }
        }
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new IllegalArgumentException("Only .csv, .xlsx, or .xls files are supported");
        }
        return importDepartmentsFromExcel(file);
    }

    private DepartmentImportResultDTO importDepartmentsFromCsv(MultipartFile file) throws IOException {
        DepartmentImportResultDTO result = new DepartmentImportResultDTO();
        Set<String> seenInFile = new HashSet<>();
        try (InputStreamReader reader = new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8);
                CSVParser parser = CSVFormat.DEFAULT.builder()
                        .setIgnoreEmptyLines(false)
                        .build()
                        .parse(reader)) {
            boolean firstNonEmpty = true;
            for (CSVRecord record : parser) {
                long recordNum = record.getRecordNumber();
                String departmentName = record.size() > 0 ? stripBom(record.get(0)).trim() : "";
                if (departmentName.isEmpty()) {
                    continue;
                }
                if (firstNonEmpty) {
                    firstNonEmpty = false;
                    if (looksLikeDepartmentHeader(departmentName)) {
                        continue;
                    }
                }
                processDepartmentRow(departmentName, (int) recordNum, result, seenInFile);
            }
        }
        return result;
    }

    private DepartmentImportResultDTO importDepartmentsFromExcel(MultipartFile file) {
        DepartmentImportResultDTO result = new DepartmentImportResultDTO();
        Set<String> seenInFile = new HashSet<>();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            int firstRow = sheet.getFirstRowNum();
            int lastRow = sheet.getLastRowNum();
            Row headerProbe = sheet.getRow(firstRow);
            if (headerProbe != null && looksLikeDepartmentHeaderRow(headerProbe, formatter)) {
                firstRow++;
            }
            for (int r = firstRow; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                String departmentName = cellString(formatter, row.getCell(0));
                if (departmentName.isEmpty()) {
                    continue;
                }
                processDepartmentRow(departmentName, r + 1, result, seenInFile);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }
        return result;
    }

    private void processDepartmentRow(
            String departmentName, int rowNumber, DepartmentImportResultDTO result, Set<String> seenInFile) {
        if (departmentName.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": department_name exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        String key = departmentName.toLowerCase();
        if (!seenInFile.add(key)) {
            result.getErrors().add("Row " + rowNumber + ": duplicate department_name in file");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        Optional<Department> existing = departmentRepository.findByDepartmentName(departmentName);
        if (existing.isPresent()) {
            result.getErrors().add("Row " + rowNumber + ": department '" + departmentName + "' already exists");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        Department department = new Department();
        department.setDepartmentName(departmentName);
        departmentRepository.save(department);
        result.setInserted(result.getInserted() + 1);
    }

    private static boolean looksLikeDepartmentHeader(String firstCell) {
        if (firstCell == null || firstCell.isEmpty()) {
            return false;
        }
        String lc = stripBom(firstCell).trim().toLowerCase();
        return lc.contains("department_name") || lc.equals("departmentname") || lc.contains("department name");
    }

    private static boolean looksLikeDepartmentHeaderRow(Row row, DataFormatter formatter) {
        return looksLikeDepartmentHeader(cellString(formatter, row.getCell(0)));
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

    public DepartmentDTO createDepartment(DepartmentDTO departmentDTO) {
        if (departmentDTO.getDepartmentName() != null && 
            departmentRepository.existsByDepartmentName(departmentDTO.getDepartmentName())) {
            throw new IllegalArgumentException("Department with name '" + departmentDTO.getDepartmentName() + "' already exists");
        }
        
        Department department = new Department();
        department.setDepartmentName(departmentDTO.getDepartmentName());
        Department savedDepartment = departmentRepository.save(department);
        return convertToDTO(savedDepartment);
    }
    
    @Transactional(readOnly = true)
    public List<DepartmentDTO> getAllDepartments() {
        return departmentRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public DepartmentDTO getDepartmentById(Long id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Department not found with id: " + id));
        return convertToDTO(department);
    }
    
    public DepartmentDTO updateDepartment(Long id, DepartmentDTO departmentDTO) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Department not found with id: " + id));
        
        if (departmentDTO.getDepartmentName() != null && 
            !department.getDepartmentName().equals(departmentDTO.getDepartmentName()) && 
            departmentRepository.existsByDepartmentName(departmentDTO.getDepartmentName())) {
            throw new IllegalArgumentException("Department with name '" + departmentDTO.getDepartmentName() + "' already exists");
        }
        
        department.setDepartmentName(departmentDTO.getDepartmentName());
        Department updatedDepartment = departmentRepository.save(department);
        return convertToDTO(updatedDepartment);
    }
    
    private DepartmentDTO convertToDTO(Department department) {
        return new DepartmentDTO(department.getDepartmentId(), department.getDepartmentName());
    }
}

