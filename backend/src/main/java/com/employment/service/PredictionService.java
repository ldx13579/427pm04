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
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class PredictionService {
    
    @Autowired
    private JobRepository jobRepository;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    private static final String CACHE_PREFIX = "prediction:";
    private static final double EPSILON = 0.001;
    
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
        
        if (jobs.isEmpty()) {
            return generateEmptyPrediction("demand", "该行业暂无岗位数据，无法进行预测");
        }
        
        if (jobs.size() < 5) {
            return generateDefaultPrediction("demand");
        }
        
        TreeMap<Integer, Integer> monthlyData = aggregateMonthlyDataWithContinuousSequence(jobs);
        
        SimpleRegression regression = new SimpleRegression();
        List<Integer> months = new ArrayList<>(monthlyData.keySet());
        
        for (int i = 0; i < months.size(); i++) {
            regression.addData(months.get(i), monthlyData.get(months.get(i)));
        }
        
        List<Map<String, Object>> predictions = new ArrayList<>();
        double currentSlope = regression.getSlope();
        double firstPrediction = regression.predict(months.get(0));
        double trendChangeRate = calculateChangeRateSafe(currentSlope * 100, firstPrediction);
        
        int lastMonthIndex = months.get(months.size() - 1);
        double previousValue = regression.predict(lastMonthIndex);
        
        for (int i = 0; i < 3; i++) {
            int monthIndex = lastMonthIndex + i + 1;
            double predicted = regression.predict(monthIndex);
            double changeRate = calculateChangeRateSafe(predicted, previousValue);
            
            Map<String, Object> monthPrediction = new HashMap<>();
            monthPrediction.put("monthOffset", i + 1);
            monthPrediction.put("predictedJobs", Math.max(0, (int) Math.round(predicted)));
            monthPrediction.put("changeRate", roundToTwoDecimals(changeRate));
            monthPrediction.put("trend", changeRate >= 0 ? "增长" : "下降");
            predictions.add(monthPrediction);
            
            previousValue = predicted;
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
        result.put("continuousMonthsCount", months.size());
        
        return result;
    }
    
    private Map<String, Object> predictSalaryByIndustry(Long industryId) {
        List<Job> jobs = jobRepository.findByIndustryId(industryId);
        
        if (jobs.isEmpty()) {
            return generateEmptyPrediction("salary", "该行业暂无岗位数据，无法进行预测");
        }
        
        if (jobs.size() < 5) {
            return generateDefaultPrediction("salary");
        }
        
        TreeMap<Integer, Double> monthlySalary = aggregateMonthlySalaryWithContinuousSequence(jobs);
        
        if (monthlySalary.isEmpty()) {
            return generateEmptyPrediction("salary", "该行业暂无有效薪资数据，无法进行预测");
        }
        
        SimpleRegression regression = new SimpleRegression();
        List<Integer> months = new ArrayList<>(monthlySalary.keySet());
        
        for (int i = 0; i < months.size(); i++) {
            regression.addData(months.get(i), monthlySalary.get(months.get(i)));
        }
        
        List<Map<String, Object>> predictions = new ArrayList<>();
        double currentSlope = regression.getSlope();
        double firstPrediction = regression.predict(months.get(0));
        double trendChangeRate = calculateChangeRateSafe(currentSlope * 100, firstPrediction);
        
        int lastMonthIndex = months.get(months.size() - 1);
        double previousValue = regression.predict(lastMonthIndex);
        
        for (int i = 0; i < 3; i++) {
            int monthIndex = lastMonthIndex + i + 1;
            double predicted = regression.predict(monthIndex);
            double changeRate = calculateChangeRateSafe(predicted, previousValue);
            
            Map<String, Object> monthPrediction = new HashMap<>();
            monthPrediction.put("monthOffset", i + 1);
            monthPrediction.put("predictedAverageSalary", Math.max(5000, roundToTwoDecimals(predicted)));
            monthPrediction.put("changeRate", roundToTwoDecimals(changeRate));
            monthPrediction.put("trend", changeRate >= 0 ? "增长" : "下降");
            predictions.add(monthPrediction);
            
            previousValue = predicted;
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
        result.put("continuousMonthsCount", months.size());
        
        return result;
    }
    
    private TreeMap<Integer, Integer> aggregateMonthlyDataWithContinuousSequence(List<Job> jobs) {
        Map<String, Integer> rawData = new TreeMap<>();
        int minMonthKey = Integer.MAX_VALUE;
        int maxMonthKey = Integer.MIN_VALUE;
        
        for (Job job : jobs) {
            if (job.getPublishDate() != null) {
                int year = job.getPublishDate().getYear();
                int month = job.getPublishDate().getMonthValue();
                String monthKeyStr = String.format("%d%02d", year, month);
                int monthKey = year * 100 + month;
                
                rawData.merge(monthKeyStr, 1, Integer::sum);
                
                if (monthKey < minMonthKey) minMonthKey = monthKey;
                if (monthKey > maxMonthKey) maxMonthKey = monthKey;
            }
        }
        
        if (rawData.isEmpty()) {
            return new TreeMap<>();
        }
        
        TreeMap<Integer, Integer> continuousData = new TreeMap<>();
        int sequenceIndex = 0;
        
        int currentYear = minMonthKey / 100;
        int currentMonth = minMonthKey % 100;
        
        while (currentYear * 100 + currentMonth <= maxMonthKey) {
            String keyStr = String.format("%d%02d", currentYear, currentMonth);
            continuousData.put(sequenceIndex, rawData.getOrDefault(keyStr, 0));
            
            sequenceIndex++;
            
            if (currentMonth == 12) {
                currentMonth = 1;
                currentYear++;
            } else {
                currentMonth++;
            }
        }
        
        return continuousData;
    }
    
    private TreeMap<Integer, Double> aggregateMonthlySalaryWithContinuousSequence(List<Job> jobs) {
        Map<String, List<BigDecimal>> rawData = new TreeMap<>();
        int minMonthKey = Integer.MAX_VALUE;
        int maxMonthKey = Integer.MIN_VALUE;
        
        for (Job job : jobs) {
            if (job.getPublishDate() != null && job.getAverageSalary().compareTo(BigDecimal.ZERO) > 0) {
                int year = job.getPublishDate().getYear();
                int month = job.getPublishDate().getMonthValue();
                String monthKeyStr = String.format("%d%02d", year, month);
                int monthKey = year * 100 + month;
                
                rawData.computeIfAbsent(monthKeyStr, k -> new ArrayList<>()).add(job.getAverageSalary());
                
                if (monthKey < minMonthKey) minMonthKey = monthKey;
                if (monthKey > maxMonthKey) maxMonthKey = monthKey;
            }
        }
        
        if (rawData.isEmpty()) {
            return new TreeMap<>();
        }
        
        Map<String, Double> monthlyAverages = new TreeMap<>();
        for (Map.Entry<String, List<BigDecimal>> entry : rawData.entrySet()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal salary : entry.getValue()) {
                sum = sum.add(salary);
            }
            monthlyAverages.put(entry.getKey(), 
                sum.divide(BigDecimal.valueOf(entry.getValue().size()), 2, RoundingMode.HALF_UP).doubleValue());
        }
        
        TreeMap<Integer, Double> continuousData = new TreeMap<>();
        int sequenceIndex = 0;
        Double previousValue = null;
        
        int currentYear = minMonthKey / 100;
        int currentMonth = minMonthKey % 100;
        
        while (currentYear * 100 + currentMonth <= maxMonthKey) {
            String keyStr = String.format("%d%02d", currentYear, currentMonth);
            Double value = monthlyAverages.get(keyStr);
            
            if (value == null) {
                value = previousValue != null ? previousValue : 0.0;
            }
            
            continuousData.put(sequenceIndex, value);
            previousValue = value;
            
            sequenceIndex++;
            
            if (currentMonth == 12) {
                currentMonth = 1;
                currentYear++;
            } else {
                currentMonth++;
            }
        }
        
        return continuousData;
    }
    
    private double calculateChangeRateSafe(double current, double previous) {
        if (Math.abs(previous) < EPSILON) {
            return 0.0;
        }
        return (current - previous) / previous * 100;
    }
    
    private Map<String, Object> generateEmptyPrediction(String type, String message) {
        Map<String, Object> result = new HashMap<>();
        result.put("modelType", "无法预测");
        result.put("confidence", 0);
        result.put("overallTrend", "无数据");
        result.put("trendChangeRate", 0.0);
        result.put("predictions", Collections.emptyList());
        result.put("historicalDataCount", 0);
        result.put("error", true);
        result.put("message", message);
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
    
    private double roundToTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
