package com.employment.repository;

import com.employment.entity.Skill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillRepository extends JpaRepository<Skill, Long> {
    
    Optional<Skill> findByName(String name);
    
    List<Skill> findByCategory(String category);
    
    @Query("SELECT s, COUNT(j) FROM Skill s JOIN s.jobs j GROUP BY s ORDER BY COUNT(j) DESC")
    List<Object[]> findPopularSkills();
    
    @Query("SELECT s, COUNT(j) FROM Skill s JOIN s.jobs j WHERE j.industry.id = :industryId GROUP BY s ORDER BY COUNT(j) DESC")
    List<Object[]> findPopularSkillsByIndustry(@Param("industryId") Long industryId);
}
