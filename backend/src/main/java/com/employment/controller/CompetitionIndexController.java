package com.employment.controller;

import com.employment.service.CompetitionIndexService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/competition")
@CrossOrigin(origins = "*")
public class CompetitionIndexController {
    
    @Autowired
    private CompetitionIndexService competitionIndexService;
    
    @GetMapping("/job/{jobId}")
    public ResponseEntity<Map<String, Object>> getJobCompetition(@PathVariable Long jobId) {
        Map<String, Object> result = competitionIndexService.calculateJobCompetition(jobId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/industry/{industryId}")
    public ResponseEntity<Map<String, Object>> getIndustryCompetition(@PathVariable Long industryId) {
        Map<String, Object> result = competitionIndexService.getIndustryCompetition(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/city/{cityId}")
    public ResponseEntity<Map<String, Object>> getCityCompetition(@PathVariable Long cityId) {
        Map<String, Object> result = competitionIndexService.getCityCompetition(cityId);
        return ResponseEntity.ok(result);
    }
}
