package com.example.crs.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.crs.dto.SenderPerformanceDTO;
import com.example.crs.service.SenderPerformanceService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/senders")
@RequiredArgsConstructor
public class SenderPerformanceController {

    private final SenderPerformanceService senderPerformanceService;

    @GetMapping("/performance")
    public ResponseEntity<List<SenderPerformanceDTO>> getSenderPerformance() {
        List<SenderPerformanceDTO> performance = senderPerformanceService.getSenderPerformance();
        return ResponseEntity.ok(performance);
    }

    @GetMapping("/performance/office/{officeId}")
    public ResponseEntity<List<SenderPerformanceDTO>> getSenderPerformanceByOffice(@PathVariable Long officeId) {
        List<SenderPerformanceDTO> performance = senderPerformanceService.getSenderPerformanceByOffice(officeId);
        return ResponseEntity.ok(performance);
    }

    @GetMapping("/performance/{senderId}")
    public ResponseEntity<?> getSenderPerformanceBySenderId(@PathVariable String senderId) {
        try {
            return ResponseEntity.ok(senderPerformanceService.getSenderPerformanceBySenderId(senderId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }

    @GetMapping("/performance/{senderId}/office/{officeId}")
    public ResponseEntity<?> getSenderPerformanceBySenderIdAndOffice(
            @PathVariable String senderId,
            @PathVariable Long officeId
    ) {
        try {
            return ResponseEntity.ok(senderPerformanceService.getSenderPerformanceBySenderIdAndOffice(senderId, officeId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
}

