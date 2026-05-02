package com.employment.service;

import com.employment.entity.Job;
import com.employment.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class SalaryRecommendationService {
    
    @Autowired
    private JobRepository jobRepository;
    
    private static final BigDecimal EPSILON = new BigDecimal("0.001");
    
    public Map<String, Object> getSalaryRecommendation(Long cityId, String education, 
                                                         Integer experienceYears, String jobTitle) {
        Map<String, Object> result = new HashMap<>();
        
        List<Job> matchingJobs = findMatchingJobs(cityId, education, experienceYears, jobTitle);
        
        result.put("strictMatchMode", true);
        
        if (matchingJobs.isEmpty()) {
            result.put("error", true);
            result.put("message", "【严格匹配模式】未找到完全符合条件的岗位数据。请注意：当前为严格匹配模式，仅返回与您输入的学历、工作年限、目标岗位完全一致的岗位。如果数据较少时建议调整条件后重试。");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("recommendedMin", null);
            result.put("recommendedMax", null);
            result.put("matchingJobsCount", 0);
            result.put("salaryDistribution", Collections.emptyList());
            result.put("suggestion", "暂无相关数据，严格匹配模式下仅返回完全符合您输入条件的岗位，避免混入不同资历层级数据。");
            return result;
        }
        
        List<BigDecimal> salaries = collectValidSalaries(matchingJobs);
        
        if (salaries.isEmpty()) {
            result.put("error", true);
            result.put("message", "【严格匹配模式】找到" + matchingJobs.size() + "个符合条件的岗位，但均缺少有效薪资数据");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("recommendedMin", null);
            result.put("recommendedMax", null);
            result.put("matchingJobsCount", matchingJobs.size());
            result.put("salaryDistribution", Collections.emptyList());
            result.put("suggestion", "严格匹配模式下仅返回完全符合您输入条件的岗位，薪资数据不完整时建议调整条件。");
            return result;
        }
        
        Collections.sort(salaries);
        
        SalaryStatistics stats = calculateSalaryStatistics(salaries);
        
        List<Map<String, Object>> distribution = buildSalaryDistribution(salaries);
        
        SalaryRange recommendedRange = calculateRecommendedRange(salaries, experienceYears);
        
        String suggestion = generateSuggestion(stats, recommendedRange, experienceYears);
        
        BigDecimal minSalary = salaries.get(0);
        BigDecimal maxSalary = salaries.get(salaries.size() - 1);
        
        result.put("error", false);
        result.put("matchingJobsCount", matchingJobs.size());
        result.put("validSalaryCount", salaries.size());
        result.put("minSalary", minSalary);
        result.put("maxSalary", maxSalary);
        result.put("averageSalary", stats.average);
        result.put("medianSalary", stats.median);
        result.put("lowerQuartile", stats.lowerQuartile);
        result.put("upperQuartile", stats.upperQuartile);
        result.put("recommendedMin", recommendedRange.min);
        result.put("recommendedMax", recommendedRange.max);
        result.put("recommendedReason", recommendedRange.reason);
        result.put("salaryDistribution", distribution);
        result.put("suggestion", suggestion);
        result.put("confidenceLevel", calculateConfidence(salaries.size(), matchingJobs.size()));
        result.put("strictMatchApplied", true);
        result.put("matchCriteria", String.format(
            "学历=%s, 工作年限=%s年, 目标岗位=%s",
            education != null ? education : "不限",
            experienceYears != null ? experienceYears : "不限",
            jobTitle != null ? jobTitle : "不限"
        ));
        
        return result;
    }
    
    private List<Job> findMatchingJobs(Long cityId, String education, 
                                        Integer experienceYears, String jobTitle) {
        return jobRepository.findByExactConditions(
            jobTitle != null ? jobTitle.trim() : null,
            cityId,
            education,
            experienceYears
        );
    }
    
    private List<BigDecimal> collectValidSalaries(List<Job> jobs) {
        List<BigDecimal> salaries = new ArrayList<>();
        
        for (Job job : jobs) {
            if (job.getMinSalary() != null && job.getMinSalary().compareTo(BigDecimal.ZERO) > 0) {
                salaries.add(job.getMinSalary());
            }
            if (job.getMaxSalary() != null && job.getMaxSalary().compareTo(BigDecimal.ZERO) > 0) {
                salaries.add(job.getMaxSalary());
            }
        }
        
        return salaries;
    }
    
    private SalaryStatistics calculateSalaryStatistics(List<BigDecimal> salaries) {
        SalaryStatistics stats = new SalaryStatistics();
        
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal s : salaries) {
            sum = sum.add(s);
        }
        stats.average = sum.divide(BigDecimal.valueOf(salaries.size()), 2, RoundingMode.HALF_UP);
        
        int n = salaries.size();
        if (n % 2 == 0) {
            stats.median = salaries.get(n/2 - 1).add(salaries.get(n/2))
                .divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
        } else {
            stats.median = salaries.get(n/2);
        }
        
        int lowerQuartileIndex = n / 4;
        int upperQuartileIndex = 3 * n / 4;
        
        stats.lowerQuartile = salaries.get(lowerQuartileIndex);
        stats.upperQuartile = salaries.get(upperQuartileIndex);
        
        return stats;
    }
    
    private List<Map<String, Object>> buildSalaryDistribution(List<BigDecimal> salaries) {
        List<Map<String, Object>> distribution = new ArrayList<>();
        
        if (salaries.isEmpty()) {
            return distribution;
        }
        
        BigDecimal min = salaries.get(0);
        BigDecimal max = salaries.get(salaries.size() - 1);
        BigDecimal range = max.subtract(min);
        
        if (range.compareTo(EPSILON) <= 0) {
            Map<String, Object> item = new HashMap<>();
            item.put("range", min + "K");
            item.put("count", salaries.size());
            item.put("percentage", 100.0);
            item.put("isRecommended", false);
            distribution.add(item);
            return distribution;
        }
        
        int bucketCount = Math.min(10, salaries.size() / 3 + 1);
        bucketCount = Math.max(3, bucketCount);
        
        BigDecimal bucketSize = range.divide(BigDecimal.valueOf(bucketCount), 2, RoundingMode.HALF_UP);
        
        int[] counts = new int[bucketCount];
        
        for (BigDecimal salary : salaries) {
            int bucketIndex = salary.subtract(min).divide(bucketSize, 0, RoundingMode.FLOOR).intValue();
            bucketIndex = Math.min(bucketIndex, bucketCount - 1);
            counts[bucketIndex]++;
        }
        
        int maxCount = 0;
        int maxIndex = 0;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > maxCount) {
                maxCount = counts[i];
                maxIndex = i;
            }
        }
        
        for (int i = 0; i < bucketCount; i++) {
            BigDecimal bucketStart = min.add(bucketSize.multiply(BigDecimal.valueOf(i)));
            BigDecimal bucketEnd = min.add(bucketSize.multiply(BigDecimal.valueOf(i + 1)));
            
            String rangeStr = i == bucketCount - 1 
                ? bucketStart.setScale(0, RoundingMode.HALF_UP) + "K+" 
                : bucketStart.setScale(0, RoundingMode.HALF_UP) + "-" + bucketEnd.setScale(0, RoundingMode.HALF_UP) + "K";
            
            Map<String, Object> item = new HashMap<>();
            item.put("range", rangeStr);
            item.put("count", counts[i]);
            item.put("percentage", salaries.size() > 0 
                ? (double) counts[i] / salaries.size() * 100 
                : 0.0);
            item.put("isRecommended", i == maxIndex || 
                (i >= maxIndex - 1 && i <= maxIndex + 1 && counts[i] >= maxCount * 0.6));
            distribution.add(item);
        }
        
        return distribution;
    }
    
    private SalaryRange calculateRecommendedRange(List<BigDecimal> salaries, Integer experienceYears) {
        SalaryRange range = new SalaryRange();
        
        if (salaries.size() < 3) {
            BigDecimal avg = salaries.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(salaries.size()), 2, RoundingMode.HALF_UP);
            range.min = avg.multiply(BigDecimal.valueOf(0.9)).setScale(2, RoundingMode.HALF_UP);
            range.max = avg.multiply(BigDecimal.valueOf(1.1)).setScale(2, RoundingMode.HALF_UP);
            range.reason = "数据量较少，基于严格匹配样本的平均值±10%建议";
            return range;
        }
        
        Collections.sort(salaries);
        int n = salaries.size();
        
        SalaryStatistics stats = calculateSalaryStatistics(salaries);
        
        BigDecimal lowerBound = stats.lowerQuartile;
        BigDecimal upperBound = stats.upperQuartile;
        
        BigDecimal recommendedMin = lowerBound.setScale(2, RoundingMode.HALF_UP);
        BigDecimal recommendedMax = upperBound.setScale(2, RoundingMode.HALF_UP);
        
        if (recommendedMin.compareTo(recommendedMax) > 0) {
            BigDecimal temp = recommendedMin;
            recommendedMin = recommendedMax;
            recommendedMax = temp;
        }
        
        range.min = recommendedMin;
        range.max = recommendedMax;
        range.reason = String.format(
            "基于严格匹配条件的%d个样本，使用四分位距分析（第25百分位至第75百分位）", 
            n
        );
        
        return range;
    }
    
    private String generateSuggestion(SalaryStatistics stats, SalaryRange range, 
                                        Integer experienceYears) {
        StringBuilder suggestion = new StringBuilder();
        
        suggestion.append("【严格匹配模式】基于完全符合您输入条件的岗位数据分析，");
        
        if (experienceYears != null && experienceYears <= 1) {
            suggestion.append("作为职场新人（" + experienceYears + "年经验），");
        } else if (experienceYears != null && experienceYears >= 5) {
            suggestion.append("作为资深从业者（" + experienceYears + "年经验），");
        } else if (experienceYears != null) {
            suggestion.append("作为有" + experienceYears + "年工作经验的从业者，");
        }
        
        suggestion.append(String.format("建议薪资期望在 %sK - %sK 之间较为合理。", 
            range.min.setScale(0, RoundingMode.HALF_UP),
            range.max.setScale(0, RoundingMode.HALF_UP)));
        
        if (stats.average.compareTo(range.max) > 0) {
            suggestion.append(" 市场平均薪资高于建议上限，可以适当提高预期。");
        } else if (stats.average.compareTo(range.min) < 0) {
            suggestion.append(" 市场平均薪资低于建议下限，建议保持理性预期。");
        }
        
        suggestion.append(" 注：本建议仅基于与您输入条件完全匹配的岗位，避免混入不同资历层级数据。");
        
        return suggestion.toString();
    }
    
    private String calculateConfidence(int validCount, int totalCount) {
        double ratio = (double) validCount / Math.max(1, totalCount);
        
        if (validCount >= 50 && ratio >= 0.8) {
            return "高";
        } else if (validCount >= 20 && ratio >= 0.6) {
            return "中";
        } else if (validCount >= 10) {
            return "低";
        } else {
            return "极低";
        }
    }
    
    public List<String> getAvailableEducations() {
        List<String> educations = jobRepository.findDistinctEducations();
        if (educations == null || educations.isEmpty()) {
            return Arrays.asList("大专", "本科", "硕士", "博士");
        }
        return educations;
    }
    
    public List<Integer> getAvailableExperiences() {
        List<Integer> experiences = jobRepository.findDistinctExperiences();
        if (experiences == null || experiences.isEmpty()) {
            return Arrays.asList(0, 1, 2, 3, 5, 8, 10);
        }
        return experiences;
    }
    
    private static class SalaryStatistics {
        BigDecimal average;
        BigDecimal median;
        BigDecimal lowerQuartile;
        BigDecimal upperQuartile;
    }
    
    private static class SalaryRange {
        BigDecimal min;
        BigDecimal max;
        String reason;
    }
}
