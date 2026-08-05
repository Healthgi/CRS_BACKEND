package com.example.crs.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.ClaimActivity;
import com.example.crs.entity.Claim;
import java.util.List;

@Repository
public interface ClaimActivityRepository extends JpaRepository<ClaimActivity, Long> {
    List<ClaimActivity> findByClaim(Claim claim);
    
    @Query("SELECT a FROM ClaimActivity a JOIN a.claim c JOIN c.transaction t WHERE t.office.officeId = :officeId")
    List<ClaimActivity> findByOfficeId(@Param("officeId") Long officeId);

    /** Eager-load claim, remittance header, and office in one query (avoids N+1 on /api/claims/activities). */
    @Query("SELECT DISTINCT a FROM ClaimActivity a JOIN FETCH a.claim c JOIN FETCH c.transaction t "
            + "LEFT JOIN FETCH t.office WHERE t.office.officeId = :officeId")
    List<ClaimActivity> findByOfficeIdWithAssociations(@Param("officeId") Long officeId);

    @Query("SELECT DISTINCT a FROM ClaimActivity a JOIN FETCH a.claim c JOIN FETCH c.transaction t LEFT JOIN FETCH t.office")
    List<ClaimActivity> findAllWithAssociations();

    @Query("SELECT DISTINCT a FROM ClaimActivity a JOIN FETCH a.claim c WHERE c.claimId = :businessClaimId")
    List<ClaimActivity> findAllByBusinessClaimId(@Param("businessClaimId") String businessClaimId);
    
    @Query("SELECT a FROM ClaimActivity a WHERE a.claim.id = :claimId")
    List<ClaimActivity> findByClaimId(@Param("claimId") Long claimId);

    List<ClaimActivity> findByClinicianId(String clinicianId);

    @Query("SELECT COALESCE(MAX(a.id), 0) FROM ClaimActivity a")
    Long findMaxId();

    List<ClaimActivity> findByIdGreaterThan(Long id);
}

