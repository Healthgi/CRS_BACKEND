package com.example.crs.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.OfficeBasicDTO;
import com.example.crs.dto.OfficeDTO;
import com.example.crs.entity.Office;
import com.example.crs.repository.OfficeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class OfficeService {
    
    private final OfficeRepository officeRepository;

    // Create Office
    public OfficeDTO createOffice(OfficeDTO officeDTO) {
        // Validate required fields for creation
        if (officeDTO.getTrn() == null || officeDTO.getTrn().isBlank()) {
            throw new IllegalArgumentException("TRN is required");
        }
        if (officeDTO.getFacilityId() == null || officeDTO.getFacilityId().isBlank()) {
            throw new IllegalArgumentException("Facility ID is required");
        }
        if (officeDTO.getDhpId() == null || officeDTO.getDhpId().isBlank()) {
            throw new IllegalArgumentException("DHP ID is required");
        }
        if (officeDTO.getDhpPassword() == null || officeDTO.getDhpPassword().isBlank()) {
            throw new IllegalArgumentException("DHP Password is required");
        }
        
        if (officeDTO.getOfficeCode() != null && 
            officeRepository.existsByOfficeCode(officeDTO.getOfficeCode())) {
            throw new IllegalArgumentException("Office with code '" + officeDTO.getOfficeCode() + "' already exists");
        }
        if (officeRepository.existsByTrn(officeDTO.getTrn())) {
            throw new IllegalArgumentException("TRN already exists");
        }
        if (officeRepository.existsByFacilityId(officeDTO.getFacilityId())) {
            throw new IllegalArgumentException("Facility ID already exists");
        }
        if (officeRepository.existsByDhpId(officeDTO.getDhpId())) {
            throw new IllegalArgumentException("DHP ID already exists");
        }

        Office office = new Office();
        office.setOfficeName(officeDTO.getOfficeName());
        office.setOfficeCode(officeDTO.getOfficeCode());
        office.setPrefix(officeDTO.getPrefix());
        office.setAddress1(officeDTO.getAddress1());
        office.setAddress2(officeDTO.getAddress2());
        office.setAddress3(officeDTO.getAddress3());
        office.setOfficeTele(officeDTO.getOfficeTele());
        office.setOfficeMobile(officeDTO.getOfficeMobile());
        office.setPincode(officeDTO.getPincode());
        office.setTrn(officeDTO.getTrn());
        office.setFacilityId(officeDTO.getFacilityId());
        office.setDhpId(officeDTO.getDhpId());
        // dhpPassword is stored in plain text as it's needed for SOAP authentication
        office.setDhpPassword(officeDTO.getDhpPassword());

        Office savedOffice = officeRepository.save(office);
        return convertToDTO(savedOffice);
    }

    // Get All Offices
    @Transactional(readOnly = true)
    public List<OfficeDTO> getAllOffices() {
        return officeRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    // Get All Offices (Basic Fields)
    @Transactional(readOnly = true)
    public List<OfficeBasicDTO> getAllOfficesBasic() {
        return officeRepository.findAll().stream()
                .map(this::convertToBasicDTO)
                .collect(Collectors.toList());
    }

    // Get Office By ID
    @Transactional(readOnly = true)
    public OfficeDTO getOfficeById(Long id) {
        Office office = officeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Office not found with id: " + id));
        return convertToDTO(office);
    }

    // Get Office Name By Facility ID
    @Transactional(readOnly = true)
    public String getOfficeNameByFacilityId(String facilityId) {
        Office office = officeRepository.findByFacilityId(facilityId)
                .orElseThrow(() -> new IllegalArgumentException("Office not found with facilityId: " + facilityId));
        return office.getOfficeName();
    }

    // Update Office
    public OfficeDTO updateOffice(Long id, OfficeDTO officeDTO) {
        Office office = officeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Office not found with id: " + id));

        // Validate unique constraints if fields are being updated
        if (officeDTO.getOfficeCode() != null && 
            !office.getOfficeCode().equals(officeDTO.getOfficeCode()) && 
            officeRepository.existsByOfficeCode(officeDTO.getOfficeCode())) {
            throw new IllegalArgumentException("Office with code '" + officeDTO.getOfficeCode() + "' already exists");
        }
        if (officeDTO.getTrn() != null && 
            !office.getTrn().equals(officeDTO.getTrn()) && 
            officeRepository.existsByTrn(officeDTO.getTrn())) {
            throw new IllegalArgumentException("TRN already exists");
        }
        if (officeDTO.getFacilityId() != null && 
            !office.getFacilityId().equals(officeDTO.getFacilityId()) && 
            officeRepository.existsByFacilityId(officeDTO.getFacilityId())) {
            throw new IllegalArgumentException("Facility ID already exists");
        }
        if (officeDTO.getDhpId() != null && 
            !office.getDhpId().equals(officeDTO.getDhpId()) && 
            officeRepository.existsByDhpId(officeDTO.getDhpId())) {
            throw new IllegalArgumentException("DHP ID already exists");
        }

        // Update only non-null fields (partial update)
        if (officeDTO.getOfficeName() != null) {
            office.setOfficeName(officeDTO.getOfficeName());
        }
        if (officeDTO.getOfficeCode() != null) {
            office.setOfficeCode(officeDTO.getOfficeCode());
        }
        if (officeDTO.getPrefix() != null) {
            office.setPrefix(officeDTO.getPrefix());
        }
        if (officeDTO.getAddress1() != null) {
            office.setAddress1(officeDTO.getAddress1());
        }
        if (officeDTO.getAddress2() != null) {
            office.setAddress2(officeDTO.getAddress2());
        }
        if (officeDTO.getAddress3() != null) {
            office.setAddress3(officeDTO.getAddress3());
        }
        if (officeDTO.getOfficeTele() != null) {
            office.setOfficeTele(officeDTO.getOfficeTele());
        }
        if (officeDTO.getOfficeMobile() != null) {
            office.setOfficeMobile(officeDTO.getOfficeMobile());
        }
        if (officeDTO.getPincode() != null) {
            office.setPincode(officeDTO.getPincode());
        }
        if (officeDTO.getTrn() != null) {
            office.setTrn(officeDTO.getTrn());
        }
        if (officeDTO.getFacilityId() != null) {
            office.setFacilityId(officeDTO.getFacilityId());
        }
        if (officeDTO.getDhpId() != null) {
            office.setDhpId(officeDTO.getDhpId());
        }
        if (officeDTO.getDhpPassword() != null) {
            // dhpPassword is stored in plain text as it's needed for SOAP authentication
            office.setDhpPassword(officeDTO.getDhpPassword());
        }

        Office updatedOffice = officeRepository.save(office);
        return convertToDTO(updatedOffice);
    }

    // Convert Entity to DTO
    private OfficeDTO convertToDTO(Office office) {
        OfficeDTO dto = new OfficeDTO();
        dto.setOfficeId(office.getOfficeId());
        dto.setOfficeName(office.getOfficeName());
        dto.setOfficeCode(office.getOfficeCode());
        dto.setPrefix(office.getPrefix());
        dto.setAddress1(office.getAddress1());
        dto.setAddress2(office.getAddress2());
        dto.setAddress3(office.getAddress3());
        dto.setOfficeTele(office.getOfficeTele());
        dto.setOfficeMobile(office.getOfficeMobile());
        dto.setPincode(office.getPincode());
        dto.setTrn(office.getTrn());
        dto.setFacilityId(office.getFacilityId());
        dto.setDhpId(office.getDhpId());
        return dto;
    }

    private OfficeBasicDTO convertToBasicDTO(Office office) {
        return OfficeBasicDTO.builder()
                .officeId(office.getOfficeId())
                .facilityId(office.getFacilityId())
                .officeName(office.getOfficeName())
                .build();
    }
}
