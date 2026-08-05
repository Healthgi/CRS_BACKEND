package com.example.crs.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.Transaction;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findByOfficeOfficeId(Long officeId);
    Optional<Transaction> findByFileIdAndOfficeOfficeId(String fileId, Long officeId);
    boolean existsByFileIdAndOfficeOfficeId(String fileId, Long officeId);

    /**
     * Case-insensitive, trim-normalized file name uniqueness check per office.
     * DHPO occasionally returns the same logical remittance file with different casings
     * (e.g. {@code RA-FILE.XML} vs {@code ra-file.xml}), so plain equality would let
     * duplicates slip in. The {@code :fileName} arg should already be trimmed by the
     * caller; this query additionally trims/lowers the stored column for safety.
     */
    @Query("""
            SELECT COUNT(t) > 0
            FROM Transaction t
            WHERE LOWER(TRIM(t.fileName)) = LOWER(TRIM(:fileName))
              AND t.office.officeId = :officeId
            """)
    boolean existsByFileNameNormalizedAndOfficeId(@Param("fileName") String fileName,
                                                  @Param("officeId") Long officeId);

    List<Transaction> findByIsExtracted(Integer isExtracted);
    List<Transaction> findByOfficeOfficeIdAndIsExtracted(Long officeId, Integer isExtracted);
    Optional<Transaction> findByFileId(String fileId);
    boolean existsByOfficeOfficeIdAndIsExtracted(Long officeId, Integer isExtracted);
}

