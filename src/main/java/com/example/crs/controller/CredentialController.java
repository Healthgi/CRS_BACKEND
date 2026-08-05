package com.example.crs.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.crs.dto.CredentialDTO;
import com.example.crs.service.CredentialService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/credentials")
@RequiredArgsConstructor
public class CredentialController {
    
    private final CredentialService credentialService;
    
    @PostMapping
    public ResponseEntity<CredentialDTO> createCredential(@Valid @RequestBody CredentialDTO credentialDTO) {
        CredentialDTO createdCredential = credentialService.createCredential(credentialDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdCredential);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<CredentialDTO> getCredentialById(@PathVariable Long id) {
        CredentialDTO credential = credentialService.getCredentialById(id);
        return ResponseEntity.ok(credential);
    }
}

