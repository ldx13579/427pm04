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
        
        if (matchingJobs.isEmpty()) {
            result.put("error", true);
            result.put("message", "未找到符合条件的岗位数据，无法提供薪资建议");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("recommendedMin", null);
            result.put("recommendedMax", null);
            result.put("matchingJobsCount", 0);
            result.put("salaryDistribution", Collections.emptyList());
            result.put("suggestion", "暂无相关数据，建议参考行业平均水平");
            return result;
        }
        
        List<BigDecimal> salaries = collectValidSalaries(matchingJobs);
        
        if (salaries.isEmpty()) {
            result.put("error", true);
            result.put("message", "找到符合条件的岗位，但缺少有效薪资数据");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("recommendedMin", null);
            result.put("recommendedMax", null);
            result.put("matchingJobsCount", matchingJobs.size());
            result.put("salaryDistribution", Collections.emptyList());
            result.put("suggestion", "薪资数据不完整，建议扩大搜索范围");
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
        
        return result;
    }
    
    private List<Job> findMatchingJobs(Long cityId, String education, 
                                        Integer experienceYears, String jobTitle) {
        List<Job> jobs;
        
        if (jobTitle != null && !jobTitle.trim().isEmpty()) {
            jobs = jobRepository.findByJobTitleAndConditions(
                jobTitle.trim(), 
                cityId, 
                education, 
                experienceYears
            );
            
            if (jobs.size() < 10) {
                List<Job> broaderJobs = jobRepository.findByConditions(
                    cityId, education, 
                    experienceYears != null ? Math.max(0, experienceYears - 2) : null,
                    experienceYears != null ? experienceYears + 2 : null
                );
                if (broaderJobs.size() > jobs.size()) {
                    return broaderJobs;
                }
            }
        } else {
            jobs = jobRepository.findByConditions(
                cityId, 
                education, 
                experienceYears != null ? Math.max(0, experienceYears - 1) : null,
                experienceYears != null ? experienceYears + 1 : null
            );
            
            if (jobs.size() < 10) {
                jobs = jobRepository.findByConditions(
                    cityId, 
                    education, 
                    experienceYears != null ? Math.max(0, experienceYears - 3) : null,
                    experienceYears != null ? experienceYears + 3 : null
                );
            }
        }
        
        return jobs;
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
            range.min = avg.multiply(BigDecimal.valueOf(0.85)).setScale(2, RoundingMode.HALF_UP);
            range.max = avg.multiply(BigDecimal.valueOf(1.15)).setScale(2, RoundingMode.HALF_UP);
            range.reason = "数据量较少，基于平均值±15%建议";
            return range;
        }
        
        Collections.sort(salaries);
        int n = salaries.size();
        
        SalaryStatistics stats = calculateSalaryStatistics(salaries);
        
        double experienceFactor = 1.0;
        if (experienceYears != null) {
            if (experienceYears <= 1) {
                experienceFactor = 0.9;
            } else if (experienceYears <= 3) {
                experienceFactor = 0.95;
            } else if (experienceYears <= 5) {
                experienceFactor = 1.0;
            } else if (experienceYears <= 10) {
                experienceFactor = 1.1;
            } else {
                experienceFactor = 1.15;
            }
        }
        
        BigDecimal lowerBound = stats.lowerQuartile;
        BigDecimal upperBound = stats.upperQuartile;
        
        BigDecimal recommendedMin = lowerBound.multiply(BigDecimal.valueOf(experienceFactor))
            .setScale(2, RoundingMode.HALF_UP);
        BigDecimal recommendedMax = upperBound.multiply(BigDecimal.valueOf(experienceFactor * 1.05))
            .setScale(2, RoundingMode.HALF_UP);
        
        if (recommendedMin.compareTo(recommendedMax) > 0) {
            BigDecimal temp = recommendedMin;
            recommendedMin = recommendedMax;
            recommendedMax = temp;
        }
        
        range.min = recommendedMin;
        range.max = recommendedMax;
        range.reason = String.format(
            "基于四分位距分析（数据量%d），建议区间为第25百分位至第75百分位", 
            n
        );
        
        if (experienceYears != null) {
            range.reason += String.format("（已考虑%d年工作经验因素）", experienceYears);
        }
        
        return range;
    }
    
    private String generateSuggestion(SalaryStatistics stats, SalaryRange range, 
                                        Integer experienceYears) {
        StringBuilder suggestion = new StringBuilder();
        
        suggestion.append("根据当前市场数据分析，");
        
        if (experienceYears != null && experienceYears <= 1) {
            suggestion.append("作为职场新人，");
        } else if (experienceYears != null && experienceYears >= 5) {
            suggestion.append("作为资深从业者，");
        }
        
        suggestion.append(String.format("建议薪资期望在 %sK - %sK 之间较为合理。", 
            range.min.setScale(0, RoundingMode.HALF_UP),
            range.max.setScale(0, RoundingMode.HALF_UP)));
        
        if (stats.average.compareTo(range.max) > 0) {
            suggestion.append(" 市场平均薪资高于建议上限，可以适当提高预期。");
        } else if (stats.average.compareTo(range.min) < 0) {
            suggestion.append(" 市场平均薪资低于建议下限，建议保持理性预期。");
        }
        
        suggestion.append(" 面试时可根据公司规模、行业前景等因素灵活调整。");
        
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
