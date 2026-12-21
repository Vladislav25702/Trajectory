package com.example.demo.repository;

import com.example.demo.model.Methodist;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface MethodistRepository extends JpaRepository<Methodist, Long> {
    Optional<Methodist> findByUserId(Long userId);
}