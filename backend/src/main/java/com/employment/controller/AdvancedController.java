package com.employment.controller;

import com.employment.service.CareerTransitionService;
import com.employment.service.SalaryRecommendationService;
import com.employment.service.SkillDecayService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/advanced")
@CrossOrigin(origins = "*")
public class AdvancedController {
    
    @Autowired
    private SkillDecayService skillDecayService;
    
    @Autowired
    private SalaryRecommendationService salaryRecommendationService;
    
    @Autowired
    private CareerTransitionService careerTransitionService;
    
    @GetMapping("/skill-decay")
    public ResponseEntity<Map<String, Object>> analyzeSkillDecay(
            @RequestParam("skillName") String skillName) {
        if (skillName == null || skillName.trim().isEmpty()) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "请输入技能名称");
            error.put("skillName", "");
            error.put("minSalary", null);
            error.put("maxSalary", null);
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = skillDecayService.analyzeSkillDecay(skillName.trim());
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/salary-recommendation")
    public ResponseEntity<Map<String, Object>> getSalaryRecommendation(
            @RequestParam(value = "cityId", required = false) Long cityId,
            @RequestParam(value = "education", required = false) String education,
            @RequestParam(value = "experienceYears", required = false) Integer experienceYears,
            @RequestParam(value = "jobTitle", required = false) String jobTitle) {
        
        Map<String, Object> result = salaryRecommendationService.getSalaryRecommendation(
            cityId, education, experienceYears, jobTitle);
        
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/salary-options")
    public ResponseEntity<Map<String, Object>> getSalaryOptions() {
        Map<String, Object> result = new HashMap<>();
        
        List<String> educations = salaryRecommendationService.getAvailableEducations();
        List<Integer> experiences = salaryRecommendationService.getAvailableExperiences();
        
        result.put("educations", educations);
        result.put("experiences", experiences);
        
        return ResponseEntity.ok(result);
    }
    
    @GetMapping("/career-transition")
    public ResponseEntity<Map<String, Object>> getCareerTransitionMatrix(
            @RequestParam("currentIndustryId") Long currentIndustryId,
            @RequestParam(value = "currentJobTitle", required = false) String currentJobTitle) {
        
        if (currentIndustryId == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", true);
            error.put("message", "请选择当前行业");
            error.put("matrixData", java.util.Collections.emptyList());
            error.put("minSalary", null);
            error.put("maxSalary", null);
            return ResponseEntity.ok(error);
        }
        
        Map<String, Object> result = careerTransitionService.getCareerTransitionMatrix(
            currentIndustryId, currentJobTitle);
        
        return ResponseEntity.ok(result);
    }
}
