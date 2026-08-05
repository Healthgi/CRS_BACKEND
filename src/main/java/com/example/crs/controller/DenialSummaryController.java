package com.example.crs.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.crs.dto.DenialSpecialtySummaryDTO;
import com.example.crs.service.DenialSummaryService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/denial-summary")
@RequiredArgsConstructor
public class DenialSummaryController {

    private final DenialSummaryService denialSummaryService;

    @GetMapping("/specialty")
    public ResponseEntity<List<DenialSpecialtySummaryDTO>> getDenialSummaryBySpecialty() {
        return ResponseEntity.ok(denialSummaryService.getDenialSummaryBySpecialty());
    }

    @GetMapping("/specialty/office/{officeId}")
    public ResponseEntity<List<DenialSpecialtySummaryDTO>> getDenialSummaryBySpecialtyByOffice(
            @PathVariable Long officeId
    ) {
        return ResponseEntity.ok(denialSummaryService.getDenialSummaryBySpecialtyByOffice(officeId));
    }
}

