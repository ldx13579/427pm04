package com.employment.service;

import com.employment.entity.Job;
import com.employment.repository.JobRepository;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
        
        List<Map.Entry<Integer, Integer>> monthlyDataList = aggregateMonthlyDataWithActualPointsOnly(jobs);
        
        if (monthlyDataList.size() < 2) {
            return generateEmptyPrediction("demand", "数据点不足，无法进行趋势预测");
        }
        
        SimpleRegression regression = new SimpleRegression();
        List<Integer> actualValues = new ArrayList<>();
        
        for (int i = 0; i < monthlyDataList.size(); i++) {
            Map.Entry<Integer, Integer> entry = monthlyDataList.get(i);
            regression.addData(i, entry.getValue());
            actualValues.add(entry.getValue());
        }
        
        double averageLastThreeMonths = calculateAverageLastN(actualValues, 3);
        
        List<Map<String, Object>> predictions = new ArrayList<>();
        int lastIndex = monthlyDataList.size() - 1;
        
        for (int i = 0; i < 3; i++) {
            int predictIndex = lastIndex + i + 1;
            double predicted = regression.predict(predictIndex);
            
            double changeRate = calculateChangeRateSafe(predicted, averageLastThreeMonths);
            
            Map<String, Object> monthPrediction = new HashMap<>();
            monthPrediction.put("monthOffset", i + 1);
            monthPrediction.put("predictedJobs", Math.max(0, (int) Math.round(predicted)));
            monthPrediction.put("changeRate", roundToTwoDecimals(changeRate));
            monthPrediction.put("trend", changeRate >= 0 ? "增长" : "下降");
            monthPrediction.put("baselineAverage", roundToTwoDecimals(averageLastThreeMonths));
            predictions.add(monthPrediction);
        }
        
        double trendChangeRate = calculateChangeRateSafe(
            regression.predict(lastIndex + 1), 
            averageLastThreeMonths
        );
        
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
        result.put("averageLastThreeMonths", roundToTwoDecimals(averageLastThreeMonths));
        result.put("predictions", predictions);
        result.put("historicalDataCount", jobs.size());
        result.put("actualDataPointsCount", monthlyDataList.size());
        result.put("minSalary", null);
        result.put("maxSalary", null);
        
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
        
        List<Map.Entry<Integer, Double>> monthlySalaryList = aggregateMonthlySalaryWithActualPointsOnly(jobs);
        
        if (monthlySalaryList.isEmpty()) {
            return generateEmptyPrediction("salary", "该行业暂无有效薪资数据，无法进行预测");
        }
        
        if (monthlySalaryList.size() < 2) {
            return generateEmptyPrediction("salary", "数据点不足，无法进行薪资趋势预测");
        }
        
        SimpleRegression regression = new SimpleRegression();
        List<Double> actualSalaries = new ArrayList<>();
        
        for (int i = 0; i < monthlySalaryList.size(); i++) {
            Map.Entry<Integer, Double> entry = monthlySalaryList.get(i);
            regression.addData(i, entry.getValue());
            actualSalaries.add(entry.getValue());
        }
        
        double averageLastThreeMonths = calculateAverageLastN(actualSalaries, 3);
        
        List<Map<String, Object>> predictions = new ArrayList<>();
        int lastIndex = monthlySalaryList.size() - 1;
        
        for (int i = 0; i < 3; i++) {
            int predictIndex = lastIndex + i + 1;
            double predicted = regression.predict(predictIndex);
            
            double changeRate = calculateChangeRateSafe(predicted, averageLastThreeMonths);
            
            Map<String, Object> monthPrediction = new HashMap<>();
            monthPrediction.put("monthOffset", i + 1);
            monthPrediction.put("predictedAverageSalary", Math.max(5000, roundToTwoDecimals(predicted)));
            monthPrediction.put("changeRate", roundToTwoDecimals(changeRate));
            monthPrediction.put("trend", changeRate >= 0 ? "增长" : "下降");
            monthPrediction.put("baselineAverage", roundToTwoDecimals(averageLastThreeMonths));
            predictions.add(monthPrediction);
        }
        
        double trendChangeRate = calculateChangeRateSafe(
            regression.predict(lastIndex + 1), 
            averageLastThreeMonths
        );
        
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
        result.put("averageLastThreeMonths", roundToTwoDecimals(averageLastThreeMonths));
        result.put("predictions", predictions);
        result.put("historicalDataCount", jobs.size());
        result.put("actualDataPointsCount", monthlySalaryList.size());
        result.put("minSalary", null);
        result.put("maxSalary", null);
        
        return result;
    }
    
    private List<Map.Entry<Integer, Integer>> aggregateMonthlyDataWithActualPointsOnly(List<Job> jobs) {
        TreeMap<Integer, Integer> actualData = new TreeMap<>();
        
        for (Job job : jobs) {
            if (job.getPublishDate() != null) {
                int year = job.getPublishDate().getYear();
                int month = job.getPublishDate().getMonthValue();
                int monthKey = year * 100 + month;
                actualData.merge(monthKey, 1, Integer::sum);
            }
        }
        
        return new ArrayList<>(actualData.entrySet());
    }
    
    private List<Map.Entry<Integer, Double>> aggregateMonthlySalaryWithActualPointsOnly(List<Job> jobs) {
        TreeMap<Integer, List<BigDecimal>> actualData = new TreeMap<>();
        
        for (Job job : jobs) {
            if (job.getPublishDate() != null && job.getAverageSalary().compareTo(BigDecimal.ZERO) > 0) {
                int year = job.getPublishDate().getYear();
                int month = job.getPublishDate().getMonthValue();
                int monthKey = year * 100 + month;
                actualData.computeIfAbsent(monthKey, k -> new ArrayList<>()).add(job.getAverageSalary());
            }
        }
        
        TreeMap<Integer, Double> monthlyAverages = new TreeMap<>();
        for (Map.Entry<Integer, List<BigDecimal>> entry : actualData.entrySet()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal salary : entry.getValue()) {
                sum = sum.add(salary);
            }
            monthlyAverages.put(entry.getKey(), 
                sum.divide(BigDecimal.valueOf(entry.getValue().size()), 2, RoundingMode.HALF_UP).doubleValue());
        }
        
        return new ArrayList<>(monthlyAverages.entrySet());
    }
    
    private <T extends Number> double calculateAverageLastN(List<T> values, int n) {
        if (values.isEmpty()) {
            return 0.0;
        }
        
        int startIndex = Math.max(0, values.size() - n);
        double sum = 0.0;
        int count = 0;
        
        for (int i = startIndex; i < values.size(); i++) {
            sum += values.get(i).doubleValue();
            count++;
        }
        
        return count > 0 ? sum / count : 0.0;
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
        result.put("averageLastThreeMonths", 0.0);
        result.put("predictions", Collections.emptyList());
        result.put("historicalDataCount", 0);
        result.put("actualDataPointsCount", 0);
        result.put("error", true);
        result.put("message", message);
        result.put("minSalary", null);
        result.put("maxSalary", null);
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
            monthPrediction.put("baselineAverage", 50.0);
            predictions.add(monthPrediction);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("modelType", "默认预测（数据不足）");
        result.put("confidence", 60);
        result.put("overallTrend", "预计保持稳定增长");
        result.put("trendChangeRate", 3.0);
        result.put("averageLastThreeMonths", 50.0);
        result.put("predictions", predictions);
        result.put("historicalDataCount", 0);
        result.put("actualDataPointsCount", 0);
        result.put("note", "历史数据不足，使用默认趋势预测");
        result.put("minSalary", null);
        result.put("maxSalary", null);
        
        return result;
    }
    
    private double roundToTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
