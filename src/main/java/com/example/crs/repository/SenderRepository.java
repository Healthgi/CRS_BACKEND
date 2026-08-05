package com.example.crs.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.crs.entity.Sender;

@Repository
public interface SenderRepository extends JpaRepository<Sender, Long> {

    Optional<Sender> findBySenderId(String senderId);

    boolean existsBySenderId(String senderId);
}

