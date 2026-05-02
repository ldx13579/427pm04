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
    
    @Query("SELECT j FROM Job j JOIN j.skills s WHERE s.name LIKE %:skillName%")
    List<Job> findBySkillNameContaining(@Param("skillName") String skillName);
    
    @Query("SELECT s.id, s.name, s.category, COUNT(j) FROM Job j JOIN j.skills s GROUP BY s.id, s.name, s.category")
    List<Object[]> countAllSkillsWithCategory();
    
    @Query("SELECT COUNT(j) FROM Job j JOIN j.skills s WHERE s.name = :skillName AND j.publishDate BETWEEN :startDate AND :endDate")
    Long countSkillByNameAndDateRange(@Param("skillName") String skillName, 
                                       @Param("startDate") LocalDateTime startDate, 
                                       @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT j FROM Job j WHERE " +
           "(:cityId IS NULL OR j.city.id = :cityId) AND " +
           "(:education IS NULL OR j.educationRequired = :education) AND " +
           "(:experienceMin IS NULL OR j.experienceRequired >= :experienceMin) AND " +
           "(:experienceMax IS NULL OR j.experienceRequired <= :experienceMax)")
    List<Job> findByConditions(@Param("cityId") Long cityId,
                                @Param("education") String education,
                                @Param("experienceMin") Integer experienceMin,
                                @Param("experienceMax") Integer experienceMax);
    
    @Query("SELECT j FROM Job j WHERE " +
           "(:jobTitle IS NULL OR LOWER(j.jobTitle) LIKE LOWER(CONCAT('%', :jobTitle, '%'))) AND " +
           "(:cityId IS NULL OR j.city.id = :cityId) AND " +
           "(:education IS NULL OR j.educationRequired = :education) AND " +
           "(:experience IS NULL OR j.experienceRequired <= :experience)")
    List<Job> findByJobTitleAndConditions(@Param("jobTitle") String jobTitle,
                                            @Param("cityId") Long cityId,
                                            @Param("education") String education,
                                            @Param("experience") Integer experience);
    
    @Query("SELECT s FROM Job j JOIN j.skills s WHERE j.id IN :jobIds GROUP BY s ORDER BY COUNT(j) DESC")
    List<Object[]> findSkillsByJobIds(@Param("jobIds") List<Long> jobIds);
    
    @Query("SELECT s.id, s.name, COUNT(j) as cnt FROM Job j JOIN j.skills s " +
           "WHERE j.industry.id = :industryId GROUP BY s.id, s.name ORDER BY cnt DESC")
    List<Object[]> findSkillsByIndustryId(@Param("industryId") Long industryId);
    
    @Query("SELECT j.industry.id, j.industry.name, COUNT(j), AVG(j.minSalary), AVG(j.maxSalary) " +
           "FROM Job j GROUP BY j.industry.id, j.industry.name")
    List<Object[]> getIndustryStatistics();
    
    @Query("SELECT COUNT(j), AVG(j.minSalary), AVG(j.maxSalary), AVG(j.experienceRequired) " +
           "FROM Job j WHERE j.industry.id = :industryId")
    List<Object[]> getIndustryDetailStatistics(@Param("industryId") Long industryId);
    
    @Query("SELECT j FROM Job j WHERE LOWER(j.jobTitle) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "OR LOWER(j.description) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Job> findByKeyword(@Param("keyword") String keyword);
    
    @Query("SELECT DISTINCT j.educationRequired FROM Job j WHERE j.educationRequired IS NOT NULL")
    List<String> findDistinctEducations();
    
    @Query("SELECT DISTINCT j.experienceRequired FROM Job j WHERE j.experienceRequired IS NOT NULL ORDER BY j.experienceRequired")
    List<Integer> findDistinctExperiences();
    
    @Query("SELECT j.jobTitle, COUNT(j) FROM Job j GROUP BY j.jobTitle ORDER BY COUNT(j) DESC")
    List<Object[]> countByJobTitle();
    
    @Query("SELECT j FROM Job j WHERE j.industry.id = :industryId " +
           "AND j.publishDate >= :startDate ORDER BY j.publishDate")
    List<Job> findByIndustryAndDateAfter(@Param("industryId") Long industryId, 
                                           @Param("startDate") LocalDateTime startDate);
    
    @Query("SELECT j FROM Job j WHERE " +
           "(:jobTitle IS NULL OR LOWER(j.jobTitle) LIKE LOWER(CONCAT('%', :jobTitle, '%'))) AND " +
           "(:cityId IS NULL OR j.city.id = :cityId) AND " +
           "(:education IS NULL OR j.educationRequired = :education) AND " +
           "(:experienceYears IS NULL OR j.experienceRequired = :experienceYears)")
    List<Job> findByExactConditions(@Param("jobTitle") String jobTitle,
                                     @Param("cityId") Long cityId,
                                     @Param("education") String education,
                                     @Param("experienceYears") Integer experienceYears);
    
    @Query("SELECT s.id, s.name, s.category, COUNT(j) as jobCount " +
           "FROM Job j JOIN j.skills s " +
           "WHERE j.id IN (SELECT j2.id FROM Job j2 JOIN j2.skills s2 WHERE s2.name = :targetSkillName) " +
           "AND s.name != :targetSkillName " +
           "GROUP BY s.id, s.name, s.category " +
           "ORDER BY jobCount DESC")
    List<Object[]> findSkillsInSameJobs(@Param("targetSkillName") String targetSkillName);
}
