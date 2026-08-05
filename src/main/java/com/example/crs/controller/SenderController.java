package com.example.crs.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.crs.dto.SenderDTO;
import com.example.crs.dto.SenderImportResultDTO;
import com.example.crs.service.SenderService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/senders")
@RequiredArgsConstructor
public class SenderController {

    private final SenderService senderService;

    @PostMapping
    public ResponseEntity<SenderDTO> createSender(@Valid @RequestBody SenderDTO senderDTO) {
        SenderDTO createdSender = senderService.createSender(senderDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdSender);
    }

    /** Column A / col1 = sender_id, column B / col2 = sender_name. {@code .csv}, {@code .xlsx}, {@code .xls}. Form field: {@code file}. */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SenderImportResultDTO> importSenders(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(senderService.importFromFile(file));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SenderDTO> updateSender(@PathVariable Long id, @Valid @RequestBody SenderDTO senderDTO) {
        SenderDTO updatedSender = senderService.updateSender(id, senderDTO);
        return ResponseEntity.ok(updatedSender);
    }

    @GetMapping
    public ResponseEntity<List<SenderDTO>> getAllSenders() {
        List<SenderDTO> senders = senderService.getAllSenders();
        return ResponseEntity.ok(senders);
    }

    @GetMapping("/by-senderid/{senderid}")
    public ResponseEntity<?> getSenderNameBySenderId(@PathVariable String senderid) {
        try {
            String senderName = senderService.getSenderNameBySenderId(senderid);
            return ResponseEntity.ok(Map.of("sendername", senderName));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}

