package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.CptCodeCategory;

@Repository
public interface CptCodeCategoryRepository extends JpaRepository<CptCodeCategory, Long> {
    Optional<CptCodeCategory> findByCptCode(String cptCode);
    boolean existsByCptCode(String cptCode);
}
