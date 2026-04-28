package com.employment.repository;

import com.employment.entity.Industry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IndustryRepository extends JpaRepository<Industry, Long> {
    
    Optional<Industry> findByName(String name);
    
    Optional<Industry> findByCode(String code);
}
