package com.example.crs.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.crs.dto.EncounterTypeDTO;
import com.example.crs.service.EncounterTypeService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/encounter-types")
@RequiredArgsConstructor
public class EncounterTypeController {

    private final EncounterTypeService encounterTypeService;

    @PostMapping
    public ResponseEntity<EncounterTypeDTO> insert(@Valid @RequestBody EncounterTypeDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(encounterTypeService.create(dto));
    }

    @PutMapping("/{encounterType}")
    public ResponseEntity<EncounterTypeDTO> update(
            @PathVariable String encounterType, @Valid @RequestBody EncounterTypeDTO dto) {
        return ResponseEntity.ok(encounterTypeService.updateByEncounterType(encounterType, dto));
    }

    @GetMapping
    public ResponseEntity<List<EncounterTypeDTO>> getAll() {
        return ResponseEntity.ok(encounterTypeService.findAll());
    }

    @GetMapping("/{encounterType}")
    public ResponseEntity<EncounterTypeDTO> getByEncounterType(@PathVariable String encounterType) {
        return ResponseEntity.ok(encounterTypeService.findByEncounterType(encounterType));
    }
}
