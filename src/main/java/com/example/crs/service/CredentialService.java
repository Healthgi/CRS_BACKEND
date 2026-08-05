package com.example.crs.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.crs.dto.CredentialDTO;
import com.example.crs.entity.Credential;
import com.example.crs.entity.Role;
import com.example.crs.repository.CredentialRepository;
import com.example.crs.repository.RoleRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class CredentialService {
    
    private final CredentialRepository credentialRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    
    public CredentialDTO createCredential(CredentialDTO credentialDTO) {
        // Validate username uniqueness
        if (credentialRepository.existsByUsername(credentialDTO.getUsername())) {
            throw new IllegalArgumentException("Username '" + credentialDTO.getUsername() + "' already exists");
        }
        
        // Validate role exists
        Role role = roleRepository.findById(credentialDTO.getRoleId())
                .orElseThrow(() -> new IllegalArgumentException("Role not found with id: " + credentialDTO.getRoleId()));
        
        // Create credential
        Credential credential = new Credential();
        credential.setUsername(credentialDTO.getUsername());
        // Hash password using BCrypt before storing
        credential.setPassword(passwordEncoder.encode(credentialDTO.getPassword()));
        credential.setRole(role);
        credential.setIsActive(credentialDTO.getIsActive() != null ? credentialDTO.getIsActive() : true);
        
        Credential savedCredential = credentialRepository.save(credential);
        return convertToDTO(savedCredential);
    }
    
    @Transactional(readOnly = true)
    public CredentialDTO getCredentialById(Long id) {
        Credential credential = credentialRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Credential not found with id: " + id));
        return convertToDTO(credential);
    }
    
    private CredentialDTO convertToDTO(Credential credential) {
        // Don't include password in response for security
        CredentialDTO dto = new CredentialDTO();
        dto.setCredentialId(credential.getCredentialId());
        dto.setUsername(credential.getUsername());
        dto.setIsActive(credential.getIsActive());
        if (credential.getRole() != null) {
            dto.setRoleId(credential.getRole().getRoleId());
        }
        return dto;
    }
}

