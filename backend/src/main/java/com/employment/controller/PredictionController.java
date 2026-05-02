package com.employment.controller;

import com.employment.repository.IndustryRepository;
import com.employment.service.PredictionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/prediction")
@CrossOrigin(origins = "*")
public class PredictionController {
    
    @Autowired
    private PredictionService predictionService;
    
    @Autowired
    private IndustryRepository industryRepository;
    
    @GetMapping("/industry/demand/{industryId}")
    public ResponseEntity<Map<String, Object>> predictIndustryDemand(@PathVariable Long industryId) {
        if (!industryRepository.existsById(industryId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "行业不存在，请选择有效的行业ID");
            error.put("modelType", "无法预测");
            error.put("confidence", 0);
            error.put("overallTrend", "无数据");
            error.put("trendChangeRate", 0.0);
            error.put("predictions", Collections.emptyList());
            error.put("historicalDataCount", 0);
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = predictionService.predictIndustryDemand(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/industry/salary/{industryId}")
    public ResponseEntity<Map<String, Object>> predictIndustrySalary(@PathVariable Long industryId) {
        if (!industryRepository.existsById(industryId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "行业不存在，请选择有效的行业ID");
            error.put("modelType", "无法预测");
            error.put("confidence", 0);
            error.put("overallTrend", "无数据");
            error.put("trendChangeRate", 0.0);
            error.put("predictions", Collections.emptyList());
            error.put("historicalDataCount", 0);
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = predictionService.predictIndustrySalary(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/industry/{industryId}")
    public ResponseEntity<Map<String, Object>> getIndustryFullPrediction(@PathVariable Long industryId) {
        Map<String, Object> result = new HashMap<>();
        
        if (!industryRepository.existsById(industryId)) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "行业不存在，请选择有效的行业ID");
            error.put("modelType", "无法预测");
            error.put("confidence", 0);
            error.put("overallTrend", "无数据");
            error.put("trendChangeRate", 0.0);
            error.put("predictions", Collections.emptyList());
            error.put("historicalDataCount", 0);
            
            result.put("demandPrediction", error);
            result.put("salaryPrediction", error);
            return ResponseEntity.ok(result);
        }
        
        result.put("demandPrediction", predictionService.predictIndustryDemand(industryId));
        result.put("salaryPrediction", predictionService.predictIndustrySalary(industryId));
        return ResponseEntity.ok(result);
    }
}
