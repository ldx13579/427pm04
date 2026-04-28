package com.employment.controller;

import com.employment.service.PredictionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/prediction")
@CrossOrigin(origins = "*")
public class PredictionController {
    
    @Autowired
    private PredictionService predictionService;
    
    @GetMapping("/industry/demand/{industryId}")
    public ResponseEntity<Map<String, Object>> predictIndustryDemand(@PathVariable Long industryId) {
        Map<String, Object> result = predictionService.predictIndustryDemand(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/industry/salary/{industryId}")
    public ResponseEntity<Map<String, Object>> predictIndustrySalary(@PathVariable Long industryId) {
        Map<String, Object> result = predictionService.predictIndustrySalary(industryId);
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/industry/{industryId}")
    public ResponseEntity<Map<String, Object>> getIndustryFullPrediction(@PathVariable Long industryId) {
        Map<String, Object> result = new HashMap<>();
        result.put("demandPrediction", predictionService.predictIndustryDemand(industryId));
        result.put("salaryPrediction", predictionService.predictIndustrySalary(industryId));
        return ResponseEntity.ok(result);
    }
}
