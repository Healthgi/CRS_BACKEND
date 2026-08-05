package com.example.crs.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.Claim;
import java.util.List;
import java.util.Optional;

@Repository
public interface ClaimRepository extends JpaRepository<Claim, Long> {
    Optional<Claim> findByClaimId(String claimId);
    boolean existsByClaimId(String claimId);
    
    @Query("SELECT c FROM Claim c JOIN c.transaction t WHERE t.office.officeId = :officeId")
    List<Claim> findByOfficeId(@Param("officeId") Long officeId);
    
    @Query("SELECT c FROM Claim c WHERE c.transaction.id = :remittanceHeaderId")
    List<Claim> findByRemittanceHeaderId(@Param("remittanceHeaderId") Long remittanceHeaderId);

    @Query("SELECT COALESCE(MAX(c.id), 0) FROM Claim c")
    Long findMaxId();

    List<Claim> findByIdGreaterThan(Long id);
}

