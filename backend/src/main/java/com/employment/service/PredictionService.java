package com.employment.service;

import com.employment.entity.Job;
import com.employment.repository.JobRepository;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class PredictionService {
    
    @Autowired
    private JobRepository jobRepository;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    private static final String CACHE_PREFIX = "prediction:";
    
    public Map<String, Object> predictIndustryDemand(Long industryId) {
        String cacheKey = CACHE_PREFIX + "industry:demand:" + industryId;
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        Map<String, Object> result = predictJobDemandByIndustry(industryId);
        redisTemplate.opsForValue().set(cacheKey, result, 1, TimeUnit.HOURS);
        return result;
    }
    
    public Map<String, Object> predictIndustrySalary(Long industryId) {
        String cacheKey = CACHE_PREFIX + "industry:salary:" + industryId;
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        Map<String, Object> result = predictSalaryByIndustry(industryId);
        redisTemplate.opsForValue().set(cacheKey, result, 1, TimeUnit.HOURS);
        return result;
    }
    
    private Map<String, Object> predictJobDemandByIndustry(Long industryId) {
        List<Job> jobs = jobRepository.findByIndustryId(industryId);
        
        if (jobs.size() < 5) {
            return generateDefaultPrediction("demand");
        }
        
        Map<String, Integer> monthlyData = aggregateMonthlyData(jobs);
        
        SimpleRegression regression = new SimpleRegression();
        List<Integer> months = new ArrayList<>(monthlyData.keySet().stream()
            .sorted()
            .toList());
        
        for (int i = 0; i < months.size(); i++) {
            regression.addData(i, monthlyData.get(months.get(i)));
        }
        
        List<Map<String, Object>> predictions = new ArrayList<>();
        double currentSlope = regression.getSlope();
        double trendChangeRate = currentSlope * 100;
        
        for (int i = 0; i < 3; i++) {
            double predicted = regression.predict(months.size() + i);
            double changeRate = calculateChangeRate(predicted, regression.predict(months.size() - 1));
            
            Map<String, Object> monthPrediction = new HashMap<>();
            monthPrediction.put("monthOffset", i + 1);
            monthPrediction.put("predictedJobs", Math.max(0, (int) Math.round(predicted)));
            monthPrediction.put("changeRate", roundToTwoDecimals(changeRate));
            monthPrediction.put("trend", changeRate >= 0 ? "增长" : "下降");
            predictions.add(monthPrediction);
        }
        
        String overallTrend;
        if (trendChangeRate > 5) {
            overallTrend = "快速增长";
        } else if (trendChangeRate > 0) {
            overallTrend = "稳步增长";
        } else if (trendChangeRate > -5) {
            overallTrend = "保持稳定";
        } else {
            overallTrend = "持续下降";
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("industryId", industryId);
        result.put("modelType", "时间序列回归");
        result.put("confidence", Math.min(95, Math.max(60, 70 + jobs.size() * 0.5)));
        result.put("overallTrend", overallTrend);
        result.put("trendChangeRate", roundToTwoDecimals(trendChangeRate));
        result.put("predictions", predictions);
        result.put("historicalDataCount", jobs.size());
        
        return result;
    }
    
    private Map<String, Object> predictSalaryByIndustry(Long industryId) {
        List<Job> jobs = jobRepository.findByIndustryId(industryId);
        
        if (jobs.size() < 5) {
            return generateDefaultPrediction("salary");
        }
        
        Map<String, Double> monthlySalary = aggregateMonthlySalary(jobs);
        
        SimpleRegression regression = new SimpleRegression();
        List<Integer> months = new ArrayList<>(monthlySalary.keySet().stream()
            .sorted()
            .toList());
        
        for (int i = 0; i < months.size(); i++) {
            regression.addData(i, monthlySalary.get(months.get(i)));
        }
        
        List<Map<String, Object>> predictions = new ArrayList<>();
        double currentSlope = regression.getSlope();
        double trendChangeRate = currentSlope * 100 / Math.max(1, regression.predict(0));
        
        for (int i = 0; i < 3; i++) {
            double predicted = regression.predict(months.size() + i);
            double changeRate = calculateChangeRate(predicted, regression.predict(months.size() - 1));
            
            Map<String, Object> monthPrediction = new HashMap<>();
            monthPrediction.put("monthOffset", i + 1);
            monthPrediction.put("predictedAverageSalary", Math.max(5000, roundToTwoDecimals(predicted)));
            monthPrediction.put("changeRate", roundToTwoDecimals(changeRate));
            monthPrediction.put("trend", changeRate >= 0 ? "增长" : "下降");
            predictions.add(monthPrediction);
        }
        
        String overallTrend;
        if (trendChangeRate > 3) {
            overallTrend = "薪资快速增长";
        } else if (trendChangeRate > 0) {
            overallTrend = "薪资稳步增长";
        } else if (trendChangeRate > -2) {
            overallTrend = "薪资保持稳定";
        } else {
            overallTrend = "薪资持续下降";
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("industryId", industryId);
        result.put("modelType", "线性回归预测");
        result.put("confidence", Math.min(90, Math.max(55, 65 + jobs.size() * 0.3)));
        result.put("overallTrend", overallTrend);
        result.put("trendChangeRate", roundToTwoDecimals(trendChangeRate));
        result.put("predictions", predictions);
        result.put("historicalDataCount", jobs.size());
        
        return result;
    }
    
    private Map<String, Integer> aggregateMonthlyData(List<Job> jobs) {
        Map<String, Integer> monthlyData = new TreeMap<>();
        
        for (Job job : jobs) {
            if (job.getPublishDate() != null) {
                String monthKey = String.format("%d%02d", 
                    job.getPublishDate().getYear(), 
                    job.getPublishDate().getMonthValue());
                monthlyData.merge(monthKey, 1, Integer::sum);
            }
        }
        
        return monthlyData;
    }
    
    private Map<String, Double> aggregateMonthlySalary(List<Job> jobs) {
        Map<String, List<BigDecimal>> monthlySalaries = new TreeMap<>();
        
        for (Job job : jobs) {
            if (job.getPublishDate() != null && job.getAverageSalary().compareTo(BigDecimal.ZERO) > 0) {
                String monthKey = String.format("%d%02d", 
                    job.getPublishDate().getYear(), 
                    job.getPublishDate().getMonthValue());
                monthlySalaries.computeIfAbsent(monthKey, k -> new ArrayList<>()).add(job.getAverageSalary());
            }
        }
        
        Map<String, Double> result = new TreeMap<>();
        for (Map.Entry<String, List<BigDecimal>> entry : monthlySalaries.entrySet()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal salary : entry.getValue()) {
                sum = sum.add(salary);
            }
            result.put(entry.getKey(), sum.divide(BigDecimal.valueOf(entry.getValue().size()), 2, RoundingMode.HALF_UP).doubleValue());
        }
        
        return result;
    }
    
    private Map<String, Object> generateDefaultPrediction(String type) {
        List<Map<String, Object>> predictions = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Map<String, Object> monthPrediction = new HashMap<>();
            monthPrediction.put("monthOffset", i + 1);
            if ("demand".equals(type)) {
                monthPrediction.put("predictedJobs", 50 + i * 5);
            } else {
                monthPrediction.put("predictedAverageSalary", 12000.0 + i * 200);
            }
            monthPrediction.put("changeRate", 2.5 + i * 0.5);
            monthPrediction.put("trend", "增长");
            predictions.add(monthPrediction);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("modelType", "默认预测（数据不足）");
        result.put("confidence", 60);
        result.put("overallTrend", "预计保持稳定增长");
        result.put("trendChangeRate", 3.0);
        result.put("predictions", predictions);
        result.put("historicalDataCount", 0);
        result.put("note", "历史数据不足，使用默认趋势预测");
        
        return result;
    }
    
    private double calculateChangeRate(double current, double previous) {
        if (previous == 0) return 0;
        return (current - previous) / previous * 100;
    }
    
    private double roundToTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
