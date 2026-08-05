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

import com.example.crs.dto.DesignationDTO;
import com.example.crs.service.DesignationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/designations")
@RequiredArgsConstructor
public class DesignationController {
    
    private final DesignationService designationService;
    
    @PostMapping
    public ResponseEntity<DesignationDTO> createDesignation(@Valid @RequestBody DesignationDTO designationDTO) {
        DesignationDTO createdDesignation = designationService.createDesignation(designationDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdDesignation);
    }
    
    @GetMapping
    public ResponseEntity<List<DesignationDTO>> getAllDesignations() {
        List<DesignationDTO> designations = designationService.getAllDesignations();
        return ResponseEntity.ok(designations);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<DesignationDTO> getDesignationById(@PathVariable Long id) {
        DesignationDTO designation = designationService.getDesignationById(id);
        return ResponseEntity.ok(designation);
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<DesignationDTO> updateDesignation(@PathVariable Long id, @Valid @RequestBody DesignationDTO designationDTO) {
        DesignationDTO updatedDesignation = designationService.updateDesignation(id, designationDTO);
        return ResponseEntity.ok(updatedDesignation);
    }
}

