package com.employment.controller;

import com.employment.service.SalaryAnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/salary")
@CrossOrigin(origins = "*")
public class SalaryAnalysisController {
    
    @Autowired
    private SalaryAnalysisService salaryAnalysisService;
    
    @GetMapping("/industry/{industryId}")
    public ResponseEntity<Map<String, Object>> getIndustrySalaryAnalysis(
            @PathVariable Long industryId) {
        Map<String, Object> result = salaryAnalysisService.getIndustrySalaryAnalysis(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/city/{cityId}")
    public ResponseEntity<Map<String, Object>> getCitySalaryAnalysis(
            @PathVariable Long cityId) {
        Map<String, Object> result = salaryAnalysisService.getCitySalaryAnalysis(cityId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/period")
    public ResponseEntity<Map<String, Object>> getSalaryAnalysisByPeriod(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        Map<String, Object> result = salaryAnalysisService.getSalaryAnalysisByPeriod(startDate, endDate);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/comparison")
    public ResponseEntity<Map<String, Object>> getSalaryComparison(
            @RequestParam(required = false) Long industryId,
            @RequestParam(required = false) Long cityId) {
        Map<String, Object> comparison = new HashMap<>();
        
        if (industryId != null) {
            comparison.put("industry", salaryAnalysisService.getIndustrySalaryAnalysis(industryId));
        }
        
        if (cityId != null) {
            comparison.put("city", salaryAnalysisService.getCitySalaryAnalysis(cityId));
        }
        
        return ResponseEntity.ok(comparison);
    }
}
