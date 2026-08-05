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

import com.example.crs.dto.ClinicianDTO;
import com.example.crs.dto.ClinicianImportResultDTO;
import com.example.crs.dto.ClinicianSummaryDTO;
import com.example.crs.dto.ClinicianDenialSummaryDTO;
import com.example.crs.dto.ClinicianDenialRRSummaryDTO;
import com.example.crs.service.ClinicianService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/clinicians")
@RequiredArgsConstructor
public class ClinicianController {
    
    private final ClinicianService clinicianService;
    
    @PostMapping
    public ResponseEntity<ClinicianDTO> createClinician(@Valid @RequestBody ClinicianDTO clinicianDTO) {
        ClinicianDTO createdClinician = clinicianService.createClinician(clinicianDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdClinician);
    }

    /**
     * Columns: clinicianno, clinician_name, doctor_name_as_per_heartbeat, department_id.
     * {@code .csv}, {@code .xlsx}, {@code .xls}. Form field: {@code file}. Upsert by clinicianno.
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ClinicianImportResultDTO> importClinicians(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(clinicianService.importFromFile(file));
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ClinicianDTO> updateClinician(@PathVariable Long id, @Valid @RequestBody ClinicianDTO clinicianDTO) {
        ClinicianDTO updatedClinician = clinicianService.updateClinician(id, clinicianDTO);
        return ResponseEntity.ok(updatedClinician);
    }
    
    @GetMapping
    public ResponseEntity<List<ClinicianDTO>> getAllClinicians() {
        List<ClinicianDTO> clinicians = clinicianService.getAllClinicians();
        return ResponseEntity.ok(clinicians);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ClinicianDTO> getClinicianById(@PathVariable Long id) {
        ClinicianDTO clinician = clinicianService.getClinicianById(id);
        return ResponseEntity.ok(clinician);
    }
    
    @GetMapping("/by-clinicianno/{clinicianno}")
    public ResponseEntity<?> getClinicianDetailsByClinicianno(@PathVariable String clinicianno) {
        try {
            java.util.Map<String, String> details = clinicianService.getClinicianDetailsByClinicianno(clinicianno);
            return ResponseEntity.ok(details);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    /**
     * Get clinician summaries for all clinicians (grouped by claim_activities.clinician_id)
     * Calculates claimed amount, denial amount and denial % for each clinician id.
     * If the clinician id is mapped to a clinician master (by clinicianno), clinician meta fields are populated,
     * otherwise they are returned as null.
     *
     * GET /api/clinicians/summary
     */
    @GetMapping("/summary")
    public ResponseEntity<List<ClinicianSummaryDTO>> getAllClinicianSummaries() {
        List<ClinicianSummaryDTO> summaries = clinicianService.getAllClinicianSummaries();
        return ResponseEntity.ok(summaries);
    }

    @GetMapping("/summary/office/{officeId}")
    public ResponseEntity<List<ClinicianSummaryDTO>> getAllClinicianSummariesByOffice(@PathVariable Long officeId) {
        List<ClinicianSummaryDTO> summaries = clinicianService.getAllClinicianSummariesByOffice(officeId);
        return ResponseEntity.ok(summaries);
    }

    /**
     * Denial-type-wise clinician summary.
     * Groups by denial_type (from denial_codes.denial_type) and clinician_id.
     * For each (denial_type, clinician_id) pair returns:
     *  - clinician_id
     *  - clinician_name (nullable)
     *  - doctor_name_as_per_heartbeat (nullable)
     *  - department_name (nullable)
     *  - claimed_amount
     *  - denial_amount
     *  - denial_percentage
     *
     * GET /api/clinicians/denial-summary
     */
    @GetMapping("/denial-summary")
    public ResponseEntity<List<ClinicianDenialSummaryDTO>> getClinicianDenialSummaries() {
        List<ClinicianDenialSummaryDTO> summaries = clinicianService.getClinicianDenialSummaries();
        return ResponseEntity.ok(summaries);
    }

    @GetMapping("/denial-summary/office/{officeId}")
    public ResponseEntity<List<ClinicianDenialSummaryDTO>> getClinicianDenialSummariesByOffice(@PathVariable Long officeId) {
        List<ClinicianDenialSummaryDTO> summaries = clinicianService.getClinicianDenialSummariesByOffice(officeId);
        return ResponseEntity.ok(summaries);
    }

    /**
     * Per clinician (clinician_id):
     * net_amount, unprocessed_amount, initial_rejected, current_rejected,
     * RR% (medical denials / net amount) and medical_denials (current medical).
     *
     * GET /api/clinicians/denial-rr-summary
     */
    @GetMapping("/denial-rr-summary")
    public ResponseEntity<List<ClinicianDenialRRSummaryDTO>> getClinicianDenialRrSummaries() {
        List<ClinicianDenialRRSummaryDTO> summaries = clinicianService.getClinicianDenialRrSummaries();
        return ResponseEntity.ok(summaries);
    }

    @GetMapping("/denial-rr-summary/office/{officeId}")
    public ResponseEntity<List<ClinicianDenialRRSummaryDTO>> getClinicianDenialRrSummariesByOffice(@PathVariable Long officeId) {
        List<ClinicianDenialRRSummaryDTO> summaries = clinicianService.getClinicianDenialRrSummariesByOffice(officeId);
        return ResponseEntity.ok(summaries);
    }
}

