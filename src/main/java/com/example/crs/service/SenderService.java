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

import com.example.crs.dto.SenderDTO;
import com.example.crs.dto.SenderImportResultDTO;
import com.example.crs.entity.Sender;
import com.example.crs.repository.SenderRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class SenderService {

    private final SenderRepository senderRepository;

    public SenderDTO createSender(SenderDTO senderDTO) {
        if (senderDTO.getSenderId() != null && senderRepository.existsBySenderId(senderDTO.getSenderId())) {
            throw new IllegalArgumentException(
                    "Sender with senderId '" + senderDTO.getSenderId() + "' already exists");
        }

        Sender sender = new Sender();
        sender.setSenderId(senderDTO.getSenderId());
        sender.setSenderName(senderDTO.getSenderName());

        Sender savedSender = senderRepository.save(sender);
        return convertToDTO(savedSender);
    }

    /**
     * Columns: sender_id, sender_name. Optional header row. {@code .csv}, {@code .xlsx}, {@code .xls}.
     * Upsert by {@code sender_id} (matched to {@link Sender#getSenderId()}).
     */
    public SenderImportResultDTO importFromFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is required");
        }
        String original = file.getOriginalFilename();
        String lower = original != null ? original.toLowerCase() : "";
        if (lower.endsWith(".csv")) {
            try {
                return importSendersFromCsv(file);
            } catch (IOException e) {
                throw new IllegalArgumentException("Failed to read CSV file: " + e.getMessage(), e);
            }
        }
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new IllegalArgumentException("Only .csv, .xlsx, or .xls files are supported");
        }
        return importSendersFromExcel(file);
    }

    private SenderImportResultDTO importSendersFromCsv(MultipartFile file) throws IOException {
        SenderImportResultDTO result = new SenderImportResultDTO();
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
                String senderId = stripBom(record.get(0)).trim();
                String senderName = record.get(1).trim();
                if (senderId.isEmpty() && senderName.isEmpty()) {
                    continue;
                }
                if (firstNonEmpty) {
                    firstNonEmpty = false;
                    if (looksLikeSenderHeader(senderId)) {
                        continue;
                    }
                }
                processSenderRow(senderId, senderName, (int) recordNum, result);
            }
        }
        return result;
    }

    private SenderImportResultDTO importSendersFromExcel(MultipartFile file) {
        SenderImportResultDTO result = new SenderImportResultDTO();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            int firstRow = sheet.getFirstRowNum();
            int lastRow = sheet.getLastRowNum();
            Row headerProbe = sheet.getRow(firstRow);
            if (headerProbe != null && looksLikeSenderHeaderRow(headerProbe, formatter)) {
                firstRow++;
            }
            for (int r = firstRow; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                String senderId = cellString(formatter, row.getCell(0));
                String senderName = cellString(formatter, row.getCell(1));
                if (senderId.isEmpty() && senderName.isEmpty()) {
                    continue;
                }
                processSenderRow(senderId, senderName, r + 1, result);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read Excel file: " + e.getMessage(), e);
        }
        return result;
    }

    private void processSenderRow(String senderId, String senderName, int rowNumber, SenderImportResultDTO result) {
        if (senderId.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": sender_id is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (senderName.isEmpty()) {
            result.getErrors().add("Row " + rowNumber + ": sender_name is empty");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (senderId.length() > 50) {
            result.getErrors().add("Row " + rowNumber + ": sender_id exceeds 50 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        if (senderName.length() > 100) {
            result.getErrors().add("Row " + rowNumber + ": sender_name exceeds 100 characters");
            result.setSkipped(result.getSkipped() + 1);
            return;
        }
        Optional<Sender> existing = senderRepository.findBySenderId(senderId);
        if (existing.isPresent()) {
            Sender s = existing.get();
            s.setSenderName(senderName);
            senderRepository.save(s);
            result.setUpdated(result.getUpdated() + 1);
        } else {
            Sender s = new Sender();
            s.setSenderId(senderId);
            s.setSenderName(senderName);
            senderRepository.save(s);
            result.setInserted(result.getInserted() + 1);
        }
    }

    private static boolean looksLikeSenderHeader(String firstCell) {
        if (firstCell == null || firstCell.isEmpty()) {
            return false;
        }
        String lc = stripBom(firstCell).trim().toLowerCase();
        return lc.contains("sender_id") || lc.equals("senderid") || lc.contains("sender id");
    }

    private static boolean looksLikeSenderHeaderRow(Row row, DataFormatter formatter) {
        return looksLikeSenderHeader(cellString(formatter, row.getCell(0)));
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

    @Transactional(readOnly = true)
    public List<SenderDTO> getAllSenders() {
        return senderRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public SenderDTO getSenderById(Long id) {
        Sender sender = senderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found with id: " + id));
        return convertToDTO(sender);
    }

    public SenderDTO updateSender(Long id, SenderDTO senderDTO) {
        Sender sender = senderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found with id: " + id));

        if (senderDTO.getSenderId() != null
                && !sender.getSenderId().equals(senderDTO.getSenderId())
                && senderRepository.existsBySenderId(senderDTO.getSenderId())) {
            throw new IllegalArgumentException(
                    "Sender with senderId '" + senderDTO.getSenderId() + "' already exists");
        }

        sender.setSenderId(senderDTO.getSenderId());
        sender.setSenderName(senderDTO.getSenderName());

        Sender updatedSender = senderRepository.save(sender);
        return convertToDTO(updatedSender);
    }

    @Transactional(readOnly = true)
    public String getSenderNameBySenderId(String senderId) {
        Sender sender = senderRepository.findBySenderId(senderId)
                .orElseThrow(
                        () -> new IllegalArgumentException("Sender not found with senderId: " + senderId));
        return sender.getSenderName();
    }

    private SenderDTO convertToDTO(Sender sender) {
        return new SenderDTO(sender.getId(), sender.getSenderId(), sender.getSenderName());
    }
}

