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

import com.example.crs.dto.DenialReasonDTO;
import com.example.crs.dto.DenialReasonImportResultDTO;
import com.example.crs.service.DenialReasonService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/denial-reasons")
@RequiredArgsConstructor
public class DenialReasonController {

    private final DenialReasonService denialReasonService;

    @PostMapping
    public ResponseEntity<DenialReasonDTO> insert(@Valid @RequestBody DenialReasonDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(denialReasonService.create(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DenialReasonDTO> update(@PathVariable Long id, @Valid @RequestBody DenialReasonDTO dto) {
        return ResponseEntity.ok(denialReasonService.update(id, dto));
    }

    /** Column A / col1 = denial_code, column B / col2 = denial_reasons. {@code .csv}, {@code .xlsx}, {@code .xls}. Form field: {@code file}. */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DenialReasonImportResultDTO> importFile(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(denialReasonService.importFromFile(file));
    }

    @GetMapping
    public ResponseEntity<List<DenialReasonDTO>> getAll() {
        return ResponseEntity.ok(denialReasonService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<DenialReasonDTO> getById(@PathVariable Long id) {
        return ResponseEntity.ok(denialReasonService.findById(id));
    }

    @GetMapping("/by-code/{denialCode}")
    public ResponseEntity<?> getReasonByCode(@PathVariable String denialCode) {
        try {
            String reason = denialReasonService.getDenialReasonByCode(denialCode);
            return ResponseEntity.ok(Map.of("denial_code", denialCode, "denial_reasons", reason));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}
