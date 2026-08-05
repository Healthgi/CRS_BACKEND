package com.example.crs.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.SubmissionTransaction;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubmissionTransactionRepository extends JpaRepository<SubmissionTransaction, Long> {
    boolean existsByFileIdAndOfficeOfficeId(String fileId, Long officeId);
    boolean existsByFileNameAndOfficeOfficeId(String fileName, Long officeId);
    Optional<SubmissionTransaction> findByFileId(String fileId);
    List<SubmissionTransaction> findByOfficeOfficeId(Long officeId);
    List<SubmissionTransaction> findByOfficeOfficeIdAndIsExtracted(Long officeId, Integer isExtracted);
    List<SubmissionTransaction> findByIsExtracted(Integer isExtracted);
}
