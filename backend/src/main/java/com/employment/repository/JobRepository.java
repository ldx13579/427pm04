package com.employment.repository;

import com.employment.entity.Job;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {
    
    List<Job> findByIndustryId(Long industryId);
    
    List<Job> findByCityId(Long cityId);
    
    List<Job> findByEducationRequired(String education);
    
    @Query("SELECT j FROM Job j WHERE j.publishDate BETWEEN :startDate AND :endDate")
    List<Job> findByPublishDateBetween(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT COUNT(j) FROM Job j WHERE j.industry.id = :industryId")
    Long countByIndustryId(@Param("industryId") Long industryId);
    
    @Query("SELECT COUNT(j) FROM Job j WHERE j.city.id = :cityId")
    Long countByCityId(@Param("cityId") Long cityId);
    
    @Query("SELECT AVG(j.minSalary) FROM Job j WHERE j.industry.id = :industryId")
    Double getAverageMinSalaryByIndustry(@Param("industryId") Long industryId);
    
    @Query("SELECT AVG(j.maxSalary) FROM Job j WHERE j.industry.id = :industryId")
    Double getAverageMaxSalaryByIndustry(@Param("industryId") Long industryId);
    
    @Query("SELECT j FROM Job j JOIN j.skills s WHERE s.id = :skillId")
    List<Job> findBySkillId(@Param("skillId") Long skillId);
    
    @Query("SELECT j.educationRequired, COUNT(j) FROM Job j GROUP BY j.educationRequired")
    List<Object[]> countByEducation();
}
