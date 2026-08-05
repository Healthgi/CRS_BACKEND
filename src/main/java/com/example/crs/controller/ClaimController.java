package com.example.crs.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.crs.dto.ClaimActivityDTO;
import com.example.crs.dto.ClaimCycleEventDTO;
import com.example.crs.dto.ClaimDTO;
import com.example.crs.dto.RemittanceDetailsDTO;
import com.example.crs.service.TransactionService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {
    
    private final TransactionService transactionService;
    
    /**
     * Get all claims with remittance header data for all offices or a specific office
     * GET /api/claims/office (returns all offices)
     * GET /api/claims/office/{officeId} (returns specific office)
     */
    @GetMapping("/office")
    public ResponseEntity<List<ClaimDTO>> getAllClaims() {
        try {
            List<ClaimDTO> claims = transactionService.getClaimsByOffice(null);
            return ResponseEntity.ok(claims);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        }
    }
    
    /**
     * Get all claims with remittance header data for a specific office
     * GET /api/claims/office/{officeId}
     */
    @GetMapping("/office/{officeId}")
    public ResponseEntity<List<ClaimDTO>> getClaimsByOffice(@PathVariable Long officeId) {
        try {
            List<ClaimDTO> claims = transactionService.getClaimsByOffice(officeId);
            return ResponseEntity.ok(claims);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        }
    }
    
    /**
     * Get complete remittance details with all claims and activities
     * GET /api/claims/remittance/{remittanceHeaderId}
     */
    @GetMapping("/remittance/{remittanceHeaderId}")
    public ResponseEntity<RemittanceDetailsDTO> getRemittanceDetails(@PathVariable Long remittanceHeaderId) {
        try {
            RemittanceDetailsDTO details = transactionService.getRemittanceDetailsById(remittanceHeaderId);
            return ResponseEntity.ok(details);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(null);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        }
    }
    
    /**
     * Get a single activity by ID with its claim and remittance header data
     * GET /api/claims/activities/{id}
     */
    @GetMapping("/activities/{id}")
    public ResponseEntity<ClaimActivityDTO> getActivityByIdWithDetails(@PathVariable Long id) {
        try {
            ClaimActivityDTO activity = transactionService.getActivityByIdWithDetails(id);
            return ResponseEntity.ok(activity);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(null);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        }
    }
    
    /**
     * Get all activities with their claim and remittance header data
     * GET /api/claims/activities
     * GET /api/claims/activities?officeId={officeId}
     */
    @GetMapping("/activities")
    public ResponseEntity<List<ClaimActivityDTO>> getAllActivitiesWithDetails(
            @org.springframework.web.bind.annotation.RequestParam(required = false) Long officeId) {
        try {
            List<ClaimActivityDTO> activities = transactionService.getAllActivitiesWithDetails(officeId);
            return ResponseEntity.ok(activities);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        }
    }
    
    /**
     * Get all activities for a specific claim by claim ID
     * GET /api/claims/{claimId}/activities
     */
    @GetMapping("/{claimId}/activities")
    public ResponseEntity<List<ClaimActivityDTO>> getActivitiesByClaimId(@PathVariable Long claimId) {
        try {
            List<ClaimActivityDTO> activities = transactionService.getActivitiesByClaimId(claimId);
            return ResponseEntity.ok(activities);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        }
    }

    /**
     * Get submission/remittance cycle timeline by business claim id
     * GET /api/claims/timeline/{claimId}
     */
    @GetMapping("/timeline/{claimId}")
    public ResponseEntity<?> getClaimCycleTimeline(@PathVariable String claimId) {
        try {
            List<ClaimCycleEventDTO> timeline = transactionService.getClaimCycleEvents(claimId);
            return ResponseEntity.ok(timeline);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error fetching claim cycle timeline: " + e.getMessage());
        }
    }
}

