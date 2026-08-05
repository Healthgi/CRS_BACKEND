package com.example.crs.controller;

import com.example.crs.dto.OfficeBasicDTO;
import com.example.crs.dto.OfficeDTO;
import com.example.crs.service.OfficeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/offices")
@RequiredArgsConstructor
public class OfficeController {
    
    private final OfficeService officeService;
    
    @PostMapping
    public ResponseEntity<OfficeDTO> createOffice(@Valid @RequestBody OfficeDTO officeDTO) {
        OfficeDTO createdOffice = officeService.createOffice(officeDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdOffice);
    }
    
    @GetMapping
    public ResponseEntity<List<OfficeDTO>> getAllOffices() {
        List<OfficeDTO> offices = officeService.getAllOffices();
        return ResponseEntity.ok(offices);
    }

    @GetMapping("/basic")
    public ResponseEntity<List<OfficeBasicDTO>> getAllOfficesBasic() {
        List<OfficeBasicDTO> offices = officeService.getAllOfficesBasic();
        return ResponseEntity.ok(offices);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<OfficeDTO> getOfficeById(@PathVariable Long id) {
        OfficeDTO office = officeService.getOfficeById(id);
        return ResponseEntity.ok(office);
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<OfficeDTO> updateOffice(@PathVariable Long id, @Valid @RequestBody OfficeDTO officeDTO) {
        OfficeDTO updatedOffice = officeService.updateOffice(id, officeDTO);
        return ResponseEntity.ok(updatedOffice);
    }
    
    @GetMapping("/by-facility/{facilityId}")
    public ResponseEntity<?> getOfficeNameByFacilityId(@PathVariable String facilityId) {
        try {
            String officeName = officeService.getOfficeNameByFacilityId(facilityId);
            return ResponseEntity.ok(java.util.Map.of("officeName", officeName));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}

