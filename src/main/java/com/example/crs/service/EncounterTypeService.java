package com.example.crs.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.EncounterTypeDTO;
import com.example.crs.entity.EncounterType;
import com.example.crs.repository.EncounterTypeRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class EncounterTypeService {

    private final EncounterTypeRepository encounterTypeRepository;

    public EncounterTypeDTO create(EncounterTypeDTO dto) {
        if (dto.getEncounterType() != null && encounterTypeRepository.existsByEncounterType(dto.getEncounterType())) {
            throw new IllegalArgumentException("Encounter type '" + dto.getEncounterType() + "' already exists");
        }
        EncounterType entity = new EncounterType();
        entity.setEncounterType(dto.getEncounterType());
        entity.setEncounterTypeDescription(dto.getEncounterTypeDescription());
        entity.setPatientType(dto.getPatientType());
        return toDto(encounterTypeRepository.save(entity));
    }

    public EncounterTypeDTO updateByEncounterType(String encounterType, EncounterTypeDTO dto) {
        EncounterType entity = encounterTypeRepository.findByEncounterType(encounterType)
                .orElseThrow(() -> new IllegalArgumentException("Encounter type not found: " + encounterType));
        if (dto.getEncounterType() != null
                && !entity.getEncounterType().equals(dto.getEncounterType())
                && encounterTypeRepository.existsByEncounterType(dto.getEncounterType())) {
            throw new IllegalArgumentException("Encounter type '" + dto.getEncounterType() + "' already exists");
        }
        entity.setEncounterType(dto.getEncounterType());
        entity.setEncounterTypeDescription(dto.getEncounterTypeDescription());
        entity.setPatientType(dto.getPatientType());
        return toDto(encounterTypeRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<EncounterTypeDTO> findAll() {
        return encounterTypeRepository.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public EncounterTypeDTO findByEncounterType(String encounterType) {
        EncounterType entity = encounterTypeRepository.findByEncounterType(encounterType)
                .orElseThrow(() -> new IllegalArgumentException("Encounter type not found: " + encounterType));
        return toDto(entity);
    }

    private EncounterTypeDTO toDto(EncounterType entity) {
        return new EncounterTypeDTO(
                entity.getId(),
                entity.getEncounterType(),
                entity.getEncounterTypeDescription(),
                entity.getPatientType());
    }
}
