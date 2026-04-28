package com.employment.service;

import com.employment.entity.Job;
import com.employment.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class SalaryAnalysisService {
    
    @Autowired
    private JobRepository jobRepository;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    private static final String CACHE_PREFIX = "salary:";
    
    public Map<String, Object> getIndustrySalaryAnalysis(Long industryId) {
        String cacheKey = CACHE_PREFIX + "industry:" + industryId;
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        List<Job> jobs = jobRepository.findByIndustryId(industryId);
        Map<String, Object> result = analyzeSalaries(jobs);
        
        redisTemplate.opsForValue().set(cacheKey, result, 30, TimeUnit.MINUTES);
        return result;
    }
    
    public Map<String, Object> getCitySalaryAnalysis(Long cityId) {
        String cacheKey = CACHE_PREFIX + "city:" + cityId;
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        List<Job> jobs = jobRepository.findByCityId(cityId);
        Map<String, Object> result = analyzeSalaries(jobs);
        
        redisTemplate.opsForValue().set(cacheKey, result, 30, TimeUnit.MINUTES);
        return result;
    }
    
    public Map<String, Object> getSalaryAnalysisByPeriod(LocalDateTime startDate, LocalDateTime endDate) {
        List<Job> jobs = jobRepository.findByPublishDateBetween(startDate, endDate);
        return analyzeSalaries(jobs);
    }
    
    private Map<String, Object> analyzeSalaries(List<Job> jobs) {
        Map<String, Object> result = new HashMap<>();
        
        if (jobs.isEmpty()) {
            result.put("totalJobs", 0);
            result.put("validSalaryJobs", 0);
            result.put("averageSalary", BigDecimal.ZERO);
            result.put("medianSalary", BigDecimal.ZERO);
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("salaryDistribution", Collections.emptyList());
            return result;
        }
        
        List<BigDecimal> salaries = new ArrayList<>();
        for (Job job : jobs) {
            if (job.getAverageSalary().compareTo(BigDecimal.ZERO) > 0) {
                salaries.add(job.getAverageSalary());
            }
        }
        
        if (salaries.isEmpty()) {
            result.put("totalJobs", jobs.size());
            result.put("validSalaryJobs", 0);
            result.put("averageSalary", BigDecimal.ZERO);
            result.put("medianSalary", BigDecimal.ZERO);
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("salaryDistribution", Collections.emptyList());
            return result;
        }
        
        Collections.sort(salaries);
        
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal salary : salaries) {
            sum = sum.add(salary);
        }
        BigDecimal average = sum.divide(BigDecimal.valueOf(salaries.size()), 2, RoundingMode.HALF_UP);
        
        BigDecimal median;
        int middle = salaries.size() / 2;
        if (salaries.size() % 2 == 0) {
            median = salaries.get(middle - 1).add(salaries.get(middle)).divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
        } else {
            median = salaries.get(middle);
        }
        
        BigDecimal minSalary = salaries.get(0);
        BigDecimal maxSalary = salaries.get(salaries.size() - 1);
        
        List<Map<String, Object>> distribution = calculateSalaryDistribution(salaries);
        
        result.put("totalJobs", jobs.size());
        result.put("validSalaryJobs", salaries.size());
        result.put("averageSalary", average);
        result.put("medianSalary", median);
        result.put("minSalary", minSalary);
        result.put("maxSalary", maxSalary);
        result.put("salaryDistribution", distribution);
        
        return result;
    }
    
    private List<Map<String, Object>> calculateSalaryDistribution(List<BigDecimal> salaries) {
        List<Map<String, Object>> distribution = new ArrayList<>();
        
        int[] ranges = {5, 10, 15, 20, 25, 30, 40, 50};
        int[] counts = new int[ranges.length + 1];
        
        for (BigDecimal salary : salaries) {
            double value = salary.doubleValue();
            int i;
            for (i = 0; i < ranges.length; i++) {
                if (value <= ranges[i]) {
                    counts[i]++;
                    break;
                }
            }
            if (i == ranges.length) {
                counts[ranges.length]++;
            }
        }
        
        String[] labels = {"5K以下", "5-10K", "10-15K", "15-20K", "20-25K", "25-30K", "30-40K", "40-50K", "50K以上"};
        for (int i = 0; i <= ranges.length; i++) {
            Map<String, Object> item = new HashMap<>();
            item.put("range", labels[i]);
            item.put("count", counts[i]);
            item.put("percentage", salaries.size() > 0 ? 
                (double) counts[i] / salaries.size() * 100 : 0.0);
            distribution.add(item);
        }
        
        return distribution;
    }
}
