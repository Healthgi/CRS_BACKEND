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

import com.example.crs.dto.PayerIdDTO;
import com.example.crs.dto.PayerIdImportResultDTO;
import com.example.crs.entity.PayerId;
import com.example.crs.repository.PayerIdRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class PayerIdService {
    
    private final PayerIdRepository payerIdRepository;
    
    public PayerIdDTO createPayerId(PayerIdDTO payerIdDTO) {
        if (payerIdDTO.getPayeridno() != null && 
            payerIdRepository.existsByPayeridno(payerIdDTO.getPayeridno())) {
            throw new IllegalArgumentException("Payer ID with number '" + payerIdDTO.getPayeridno() + "' already exists");
        }
        
        PayerId payerId = new PayerId();
        payerId.setPayeridno(payerIdDTO.getPayeridno());
        payerId.setPayername(payerIdDTO.getPayername());
        PayerId savedPayerId = payerIdRepository.save(payerId);
        return convertToDTO(savedPayerId);
    }
    
    @Transactional(readOnly = true)
    public List<PayerIdDTO> getAllPayerIds() {
        return payerIdRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public PayerIdDTO getPayerIdById(Long id) {
        PayerId payerId = payerIdRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Payer ID not found with id: " + id));
        return convertToDTO(payerId);
    }
    
    public PayerIdDTO updatePayerId(Long id, PayerIdDTO payerIdDTO) {
        PayerId payerId = payerIdRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Payer ID not found with id: " + id));
        
        if (payerIdDTO.getPayeridno() != null && 
            !payerId.getPayeridno().equals(payerIdDTO.getPayeridno()) && 
            payerIdRepository.existsByPayeridno(payerIdDTO.getPayeridno())) {
            throw new IllegalArgumentException("Payer ID with number '" + payerIdDTO.getPayeridno() + "' already exists");
        }
        
        payerId.setPayeridno(payerIdDTO.getPayeridno());
        payerId.setPayername(payerIdDTO.getPayername());
        PayerId updatedPayerId = payerIdRepository.save(payerId);
        return convertToDTO(updatedPayerId);
    }
    
    @Transactional(readOnly = true)
    public String getPayernameByPayeridno(String payeridno) {
        PayerId payerId = payerIdRepository.findByPayeridno(payeridno)
                .orElseThrow(() -> new IllegalArgumentException("Payer ID not found with payeridno: " + payeridno));
        return payerId.getPayername();
    }

    /**
     * First 2 columns: payeridno, payername.
     * Optional header row is skipped. Supports .xlsx and .xls.
     * Existing payeridno rows are updated.
     */
    public PayerIdImportResultDTO importFromExcel(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }

        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new IllegalArgumentException("Only .xlsx or .xls files are supported");
        }

        PayerIdImportResultDTO result = new PayerIdImportResultDTO();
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

                String payeridno = cellString(formatter, row.getCell(0));
                String payername = cellString(formatter, row.getCell(1));
                if (payeridno.isEmpty() && payername.isEmpty()) {
                    continue;
                }
                if (isLikelyHeaderRow(payeridno, payername)) {
                    continue;
                }

                processDataRow(payeridno, payername, r + 1, result);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }

        return result;
    }

    private void processDataRow(String payeridno, String payername, int rowNumber, PayerIdImportResultDTO result) {
        if (payeridno.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": payeridno is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (payername.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": payername is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (payeridno.length() > 50) {
            result.getErrors().add("Row " + rowNumber + ": payeridno exceeds 50 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (payername.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": payername exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }

        PayerId entity = payerIdRepository.findByPayeridno(payeridno).orElse(null);
        if (entity == null) {
            PayerId newEntity = new PayerId();
            newEntity.setPayeridno(payeridno);
            newEntity.setPayername(payername);
            payerIdRepository.save(newEntity);
            result.setInserted(result.getInserted() + 1);
            return;
        }

        entity.setPayername(payername);
        payerIdRepository.save(entity);
        result.setUpdated(result.getUpdated() + 1);
    }

    private static boolean looksLikeHeader(Row row, DataFormatter formatter) {
        String a = cellString(formatter, row.getCell(0));
        String b = cellString(formatter, row.getCell(1));
        return isLikelyHeaderRow(a, b);
    }

    private static boolean isLikelyHeaderRow(String payeridno, String payername) {
        String a = payeridno.trim().toLowerCase();
        String b = payername.trim().toLowerCase();
        if (a.isEmpty() && b.isEmpty()) {
            return false;
        }
        if (a.contains("payeridno") || a.contains("payer id") || a.contains("payerid")) {
            return true;
        }
        if ("payer".equals(a) && b.contains("name")) {
            return true;
        }
        if ("id".equals(a) && b.equals("name")) {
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
    
    private PayerIdDTO convertToDTO(PayerId payerId) {
        return new PayerIdDTO(payerId.getPayerid(), payerId.getPayeridno(), payerId.getPayername());
    }
}

