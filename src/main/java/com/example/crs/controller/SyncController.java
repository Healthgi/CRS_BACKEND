package com.example.crs.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.crs.dto.SyncDTO;
import com.example.crs.service.SyncService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/sync")
@RequiredArgsConstructor
public class SyncController {

    private final SyncService syncService;

    @PostMapping
    public ResponseEntity<SyncDTO> create(@Valid @RequestBody SyncDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(syncService.create(dto));
    }

    @GetMapping("/latest")
    public ResponseEntity<SyncDTO> getLatest() {
        return syncService.getLatest()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{tableId}")
    public ResponseEntity<SyncDTO> update(@PathVariable Long tableId, @Valid @RequestBody SyncDTO dto) {
        return ResponseEntity.ok(syncService.update(tableId, dto));
    }
}
