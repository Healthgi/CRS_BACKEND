package com.example.crs.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.DesignationDTO;
import com.example.crs.entity.Designation;
import com.example.crs.repository.DesignationRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class DesignationService {
    
    private final DesignationRepository designationRepository;
    
    public DesignationDTO createDesignation(DesignationDTO designationDTO) {
        if (designationDTO.getDesignationName() != null && 
            designationRepository.existsByDesignationName(designationDTO.getDesignationName())) {
            throw new IllegalArgumentException("Designation with name '" + designationDTO.getDesignationName() + "' already exists");
        }
        
        Designation designation = new Designation();
        designation.setDesignationName(designationDTO.getDesignationName());
        Designation savedDesignation = designationRepository.save(designation);
        return convertToDTO(savedDesignation);
    }
    
    @Transactional(readOnly = true)
    public List<DesignationDTO> getAllDesignations() {
        return designationRepository.findAll().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public DesignationDTO getDesignationById(Long id) {
        Designation designation = designationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Designation not found with id: " + id));
        return convertToDTO(designation);
    }
    
    public DesignationDTO updateDesignation(Long id, DesignationDTO designationDTO) {
        Designation designation = designationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Designation not found with id: " + id));
        
        if (designationDTO.getDesignationName() != null && 
            !designation.getDesignationName().equals(designationDTO.getDesignationName()) && 
            designationRepository.existsByDesignationName(designationDTO.getDesignationName())) {
            throw new IllegalArgumentException("Designation with name '" + designationDTO.getDesignationName() + "' already exists");
        }
        
        designation.setDesignationName(designationDTO.getDesignationName());
        Designation updatedDesignation = designationRepository.save(designation);
        return convertToDTO(updatedDesignation);
    }
    
    private DesignationDTO convertToDTO(Designation designation) {
        return new DesignationDTO(designation.getDesignationId(), designation.getDesignationName());
    }
}

