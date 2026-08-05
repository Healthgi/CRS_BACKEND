package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    @EntityGraph(attributePaths = {"credential", "credential.role", "office", "designation", "category"})
    Optional<User> findByEmployeeId(String employeeId);
    
    @EntityGraph(attributePaths = {"credential", "credential.role", "office", "designation", "category"})
    Optional<User> findByUsername(String username);
    
    @EntityGraph(attributePaths = {"credential", "credential.role", "office", "designation", "category"})
    Optional<User> findById(Long id);
    
    @EntityGraph(attributePaths = {"credential", "credential.role", "office", "designation", "category"})
    java.util.List<User> findAll();
    
    boolean existsByEmployeeId(String employeeId);
    boolean existsByUsername(String username);
    
    @Query("SELECT u FROM User u WHERE u.credential.credentialId = :credentialId")
    Optional<User> findByCredentialId(@Param("credentialId") Long credentialId);
}

