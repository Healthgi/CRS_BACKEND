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

import com.example.crs.dto.DenialCodeDTO;
import com.example.crs.dto.DenialCodeImportResultDTO;
import com.example.crs.service.DenialCodeService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/denial-codes")
@RequiredArgsConstructor
public class DenialCodeController {
    
    private final DenialCodeService denialCodeService;
    
    @PostMapping
    public ResponseEntity<DenialCodeDTO> createDenialCode(@Valid @RequestBody DenialCodeDTO denialCodeDTO) {
        DenialCodeDTO createdDenialCode = denialCodeService.createDenialCode(denialCodeDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdDenialCode);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DenialCodeImportResultDTO> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(denialCodeService.importFromExcel(file));
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<DenialCodeDTO> updateDenialCode(@PathVariable Long id, @Valid @RequestBody DenialCodeDTO denialCodeDTO) {
        DenialCodeDTO updatedDenialCode = denialCodeService.updateDenialCode(id, denialCodeDTO);
        return ResponseEntity.ok(updatedDenialCode);
    }
    
    @GetMapping
    public ResponseEntity<List<DenialCodeDTO>> getAllDenialCodes() {
        List<DenialCodeDTO> denialCodes = denialCodeService.getAllDenialCodes();
        return ResponseEntity.ok(denialCodes);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<DenialCodeDTO> getDenialCodeById(@PathVariable Long id) {
        DenialCodeDTO denialCode = denialCodeService.getDenialCodeById(id);
        return ResponseEntity.ok(denialCode);
    }
    
    @GetMapping("/by-code/{denialCode}")
    public ResponseEntity<?> getDenialTypeByDenialCode(@PathVariable String denialCode) {
        try {
            DenialCodeDTO denialCodeDetails = denialCodeService.getDenialCodeDetailsByDenialCode(denialCode);
            java.util.Map<String, String> body = new java.util.LinkedHashMap<>();
            body.put("denial_type", denialCodeDetails.getDenialType());
            body.put("denial_category", denialCodeDetails.getDenialCategory());
            body.put("category", denialCodeDetails.getCategory());
            return ResponseEntity.ok(body);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}

