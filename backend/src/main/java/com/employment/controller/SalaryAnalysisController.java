package com.employment.controller;

import com.employment.repository.CityRepository;
import com.employment.repository.IndustryRepository;
import com.employment.service.SalaryAnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/salary")
@CrossOrigin(origins = "*")
public class SalaryAnalysisController {
    
    @Autowired
    private SalaryAnalysisService salaryAnalysisService;
    
    @Autowired
    private IndustryRepository industryRepository;
    
    @Autowired
    private CityRepository cityRepository;
    
    @GetMapping("/industry/{industryId}")
    public ResponseEntity<Map<String, Object>> getIndustrySalaryAnalysis(
            @PathVariable Long industryId) {
        if (!industryRepository.existsById(industryId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "行业不存在，请选择有效的行业ID");
            error.put("totalJobs", 0);
            error.put("validSalaryJobs", 0);
            error.put("averageSalary", 0);
            error.put("medianSalary", 0);
            error.put("minSalary", null);
            error.put("maxSalary", null);
            error.put("salaryDistribution", Collections.emptyList());
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = salaryAnalysisService.getIndustrySalaryAnalysis(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/city/{cityId}")
    public ResponseEntity<Map<String, Object>> getCitySalaryAnalysis(
            @PathVariable Long cityId) {
        if (!cityRepository.existsById(cityId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "城市不存在，请选择有效的城市ID");
            error.put("totalJobs", 0);
            error.put("validSalaryJobs", 0);
            error.put("averageSalary", 0);
            error.put("medianSalary", 0);
            error.put("minSalary", null);
            error.put("maxSalary", null);
            error.put("salaryDistribution", Collections.emptyList());
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = salaryAnalysisService.getCitySalaryAnalysis(cityId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/period")
    public ResponseEntity<Map<String, Object>> getSalaryAnalysisByPeriod(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        if (startDate == null || endDate == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "请提供有效的起始日期和结束日期");
            error.put("totalJobs", 0);
            error.put("validSalaryJobs", 0);
            error.put("averageSalary", 0);
            error.put("medianSalary", 0);
            error.put("minSalary", null);
            error.put("maxSalary", null);
            error.put("salaryDistribution", Collections.emptyList());
            return ResponseEntity.ok(error);
        }
        
        if (startDate.isAfter(endDate)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "起始日期不能晚于结束日期");
            error.put("totalJobs", 0);
            error.put("validSalaryJobs", 0);
            error.put("averageSalary", 0);
            error.put("medianSalary", 0);
            error.put("minSalary", null);
            error.put("maxSalary", null);
            error.put("salaryDistribution", Collections.emptyList());
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = salaryAnalysisService.getSalaryAnalysisByPeriod(startDate, endDate);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/comparison")
    public ResponseEntity<Map<String, Object>> getSalaryComparison(
            @RequestParam(required = false) Long industryId,
            @RequestParam(required = false) Long cityId) {
        Map<String, Object> comparison = new HashMap<>();
        
        if (industryId != null) {
            if (industryRepository.existsById(industryId)) {
                comparison.put("industry", salaryAnalysisService.getIndustrySalaryAnalysis(industryId));
            } else {
                Map<String, Object> error = new HashMap<>();
                error.put("error", true);
                error.put("message", "行业不存在，请选择有效的行业ID");
                comparison.put("industry", error);
            }
        }
        
        if (cityId != null) {
            if (cityRepository.existsById(cityId)) {
                comparison.put("city", salaryAnalysisService.getCitySalaryAnalysis(cityId));
            } else {
                Map<String, Object> error = new HashMap<>();
                error.put("error", true);
                error.put("message", "城市不存在，请选择有效的城市ID");
                comparison.put("city", error);
            }
        }
        
        return ResponseEntity.ok(comparison);
    }
}
