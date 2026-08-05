package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.Credential;

@Repository
public interface CredentialRepository extends JpaRepository<Credential, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"role"})
    Optional<Credential> findByUsername(String username);
    boolean existsByUsername(String username);
}

