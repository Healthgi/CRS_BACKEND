package com.example.crs.controller;

import java.util.List;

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

import com.example.crs.dto.PayerIdDTO;
import com.example.crs.dto.PayerIdImportResultDTO;
import com.example.crs.service.PayerIdService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/payer-ids")
@RequiredArgsConstructor
public class PayerIdController {
    
    private final PayerIdService payerIdService;
    
    @PostMapping
    public ResponseEntity<PayerIdDTO> createPayerId(@Valid @RequestBody PayerIdDTO payerIdDTO) {
        PayerIdDTO createdPayerId = payerIdService.createPayerId(payerIdDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdPayerId);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<PayerIdImportResultDTO> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(payerIdService.importFromExcel(file));
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<PayerIdDTO> updatePayerId(@PathVariable Long id, @Valid @RequestBody PayerIdDTO payerIdDTO) {
        PayerIdDTO updatedPayerId = payerIdService.updatePayerId(id, payerIdDTO);
        return ResponseEntity.ok(updatedPayerId);
    }
    
    @GetMapping
    public ResponseEntity<List<PayerIdDTO>> getAllPayerIds() {
        List<PayerIdDTO> payerIds = payerIdService.getAllPayerIds();
        return ResponseEntity.ok(payerIds);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<PayerIdDTO> getPayerIdById(@PathVariable Long id) {
        PayerIdDTO payerId = payerIdService.getPayerIdById(id);
        return ResponseEntity.ok(payerId);
    }
    
    @GetMapping("/by-payeridno/{payeridno}")
    public ResponseEntity<?> getPayernameByPayeridno(@PathVariable String payeridno) {
        try {
            String payername = payerIdService.getPayernameByPayeridno(payeridno);
            return ResponseEntity.ok(java.util.Map.of("payername", payername));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}

