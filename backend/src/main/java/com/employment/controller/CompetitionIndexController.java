package com.employment.controller;

import com.employment.repository.CityRepository;
import com.employment.repository.IndustryRepository;
import com.employment.repository.JobRepository;
import com.employment.service.CompetitionIndexService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/competition")
@CrossOrigin(origins = "*")
public class CompetitionIndexController {
    
    @Autowired
    private CompetitionIndexService competitionIndexService;
    
    @Autowired
    private JobRepository jobRepository;
    
    @Autowired
    private IndustryRepository industryRepository;
    
    @Autowired
    private CityRepository cityRepository;
    
    @GetMapping("/job/{jobId}")
    public ResponseEntity<Map<String, Object>> getJobCompetition(@PathVariable Long jobId) {
        if (!jobRepository.existsById(jobId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "岗位不存在，请选择有效的岗位ID");
            error.put("totalJobs", 0);
            error.put("averageCompetitionIndex", 0);
            error.put("competitionLevel", "无数据");
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = competitionIndexService.calculateJobCompetition(jobId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/industry/{industryId}")
    public ResponseEntity<Map<String, Object>> getIndustryCompetition(@PathVariable Long industryId) {
        if (!industryRepository.existsById(industryId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "行业不存在，请选择有效的行业ID");
            error.put("totalJobs", 0);
            error.put("totalApplyCount", 0);
            error.put("totalViewCount", 0);
            error.put("averageApplyCount", 0);
            error.put("averageCompetitionIndex", 0);
            error.put("conversionRate", 0);
            error.put("competitionLevel", "无数据");
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = competitionIndexService.getIndustryCompetition(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/city/{cityId}")
    public ResponseEntity<Map<String, Object>> getCityCompetition(@PathVariable Long cityId) {
        if (!cityRepository.existsById(cityId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "城市不存在，请选择有效的城市ID");
            error.put("totalJobs", 0);
            error.put("totalApplyCount", 0);
            error.put("totalViewCount", 0);
            error.put("averageApplyCount", 0);
            error.put("averageCompetitionIndex", 0);
            error.put("conversionRate", 0);
            error.put("competitionLevel", "无数据");
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = competitionIndexService.getCityCompetition(cityId);
        return ResponseEntity.ok(result);
    }
}
