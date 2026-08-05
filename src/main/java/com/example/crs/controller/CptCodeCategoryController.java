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

import com.example.crs.dto.CptCodeCategoryDTO;
import com.example.crs.dto.CptCodeCategoryImportResultDTO;
import com.example.crs.service.CptCodeCategoryService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/cpt-code-categories")
@RequiredArgsConstructor
public class CptCodeCategoryController {

    private final CptCodeCategoryService cptCodeCategoryService;

    @PostMapping
    public ResponseEntity<CptCodeCategoryDTO> insert(@Valid @RequestBody CptCodeCategoryDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cptCodeCategoryService.create(dto));
    }

    @GetMapping
    public ResponseEntity<List<CptCodeCategoryDTO>> getAll() {
        return ResponseEntity.ok(cptCodeCategoryService.findAll());
    }

    @PutMapping("/{tableId}")
    public ResponseEntity<CptCodeCategoryDTO> update(@PathVariable Long tableId, @Valid @RequestBody CptCodeCategoryDTO dto) {
        return ResponseEntity.ok(cptCodeCategoryService.update(tableId, dto));
    }

    @GetMapping("/by-code/{cptCode}")
    public ResponseEntity<?> getByCptCode(@PathVariable String cptCode) {
        try {
            CptCodeCategoryDTO dto = cptCodeCategoryService.findByCode(cptCode);
            return ResponseEntity.ok(Map.of("cpt_code", dto.getCptCode(), "cpt_category", dto.getCptCategory()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CptCodeCategoryImportResultDTO> importExcel(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(cptCodeCategoryService.importFromExcel(file));
    }
}
