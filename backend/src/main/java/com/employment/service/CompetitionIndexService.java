package com.employment.service;

import com.employment.entity.Job;
import com.employment.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class CompetitionIndexService {
    
    @Autowired
    private JobRepository jobRepository;
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    private static final String CACHE_PREFIX = "competition:";
    
    public Map<String, Object> calculateJobCompetition(Long jobId) {
        Optional<Job> jobOptional = jobRepository.findById(jobId);
        if (!jobOptional.isPresent()) {
            Map<String, Object> result = new HashMap<>();
            result.put("jobId", jobId);
            result.put("jobTitle", null);
            result.put("applyCount", 0);
            result.put("viewCount", 0);
            result.put("conversionRate", 0.0);
            result.put("competitionIndex", 0.0);
            result.put("competitionLevel", "无数据");
            result.put("error", true);
            result.put("message", "岗位不存在，请选择有效的岗位ID");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            return result;
        }
        
        Job job = jobOptional.get();
        Map<String, Object> result = calculateCompetitionForJob(job);
        result.put("minSalary", job.getMinSalary());
        result.put("maxSalary", job.getMaxSalary());
        return result;
    }
    
    public Map<String, Object> getIndustryCompetition(Long industryId) {
        String cacheKey = CACHE_PREFIX + "industry:" + industryId;
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        List<Job> jobs = jobRepository.findByIndustryId(industryId);
        Map<String, Object> result = calculateAverageCompetition(jobs);
        
        redisTemplate.opsForValue().set(cacheKey, result, 30, TimeUnit.MINUTES);
        return result;
    }
    
    public Map<String, Object> getCityCompetition(Long cityId) {
        String cacheKey = CACHE_PREFIX + "city:" + cityId;
        Map<String, Object> cached = (Map<String, Object>) redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return cached;
        }
        
        List<Job> jobs = jobRepository.findByCityId(cityId);
        Map<String, Object> result = calculateAverageCompetition(jobs);
        
        redisTemplate.opsForValue().set(cacheKey, result, 30, TimeUnit.MINUTES);
        return result;
    }
    
    private Map<String, Object> calculateCompetitionForJob(Job job) {
        Map<String, Object> result = new HashMap<>();
        
        int applyCount = job.getApplyCount() != null ? job.getApplyCount() : 0;
        int viewCount = job.getViewCount() != null ? job.getViewCount() : 1;
        
        double conversionRate = viewCount > 0 ? (double) applyCount / viewCount * 100 : 0;
        
        double baseIndex = Math.min(100, Math.max(1, 
            Math.log1p(applyCount) * 10 + conversionRate * 0.5));
        
        String competitionLevel;
        if (baseIndex < 20) {
            competitionLevel = "竞争较小";
        } else if (baseIndex < 40) {
            competitionLevel = "竞争一般";
        } else if (baseIndex < 60) {
            competitionLevel = "竞争中等";
        } else if (baseIndex < 80) {
            competitionLevel = "竞争激烈";
        } else {
            competitionLevel = "竞争非常激烈";
        }
        
        result.put("jobId", job.getId());
        result.put("jobTitle", job.getJobTitle());
        result.put("applyCount", applyCount);
        result.put("viewCount", viewCount);
        result.put("conversionRate", roundToTwoDecimals(conversionRate));
        result.put("competitionIndex", roundToTwoDecimals(baseIndex));
        result.put("competitionLevel", competitionLevel);
        
        return result;
    }
    
    private Map<String, Object> calculateAverageCompetition(List<Job> jobs) {
        Map<String, Object> result = new HashMap<>();
        
        if (jobs.isEmpty()) {
            result.put("totalJobs", 0);
            result.put("totalApplyCount", 0);
            result.put("totalViewCount", 0);
            result.put("averageApplyCount", 0.0);
            result.put("averageCompetitionIndex", 0.0);
            result.put("conversionRate", 0.0);
            result.put("competitionLevel", "无数据");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("error", true);
            result.put("message", "该区域暂无岗位数据");
            return result;
        }
        
        int totalApplyCount = 0;
        int totalViewCount = 0;
        double totalCompetitionIndex = 0.0;
        List<BigDecimal> allSalaries = new ArrayList<>();
        
        for (Job job : jobs) {
            int applyCount = job.getApplyCount() != null ? job.getApplyCount() : 0;
            int viewCount = job.getViewCount() != null ? job.getViewCount() : 1;
            
            totalApplyCount += applyCount;
            totalViewCount += viewCount;
            
            double conversionRate = viewCount > 0 ? (double) applyCount / viewCount * 100 : 0;
            totalCompetitionIndex += Math.min(100, Math.max(1, 
                Math.log1p(applyCount) * 10 + conversionRate * 0.5));
            
            if (job.getMinSalary() != null && job.getMinSalary().compareTo(BigDecimal.ZERO) > 0) {
                allSalaries.add(job.getMinSalary());
            }
            if (job.getMaxSalary() != null && job.getMaxSalary().compareTo(BigDecimal.ZERO) > 0) {
                allSalaries.add(job.getMaxSalary());
            }
        }
        
        double averageApplyCount = (double) totalApplyCount / jobs.size();
        double averageCompetitionIndex = totalCompetitionIndex / jobs.size();
        double conversionRate = totalViewCount > 0 ? (double) totalApplyCount / totalViewCount * 100 : 0;
        
        String competitionLevel;
        if (averageCompetitionIndex < 20) {
            competitionLevel = "竞争较小";
        } else if (averageCompetitionIndex < 40) {
            competitionLevel = "竞争一般";
        } else if (averageCompetitionIndex < 60) {
            competitionLevel = "竞争中等";
        } else if (averageCompetitionIndex < 80) {
            competitionLevel = "竞争激烈";
        } else {
            competitionLevel = "竞争非常激烈";
        }
        
        result.put("totalJobs", jobs.size());
        result.put("totalApplyCount", totalApplyCount);
        result.put("totalViewCount", totalViewCount);
        result.put("averageApplyCount", roundToTwoDecimals(averageApplyCount));
        result.put("averageCompetitionIndex", roundToTwoDecimals(averageCompetitionIndex));
        result.put("conversionRate", roundToTwoDecimals(conversionRate));
        result.put("competitionLevel", competitionLevel);
        
        if (!allSalaries.isEmpty()) {
            Collections.sort(allSalaries);
            result.put("minSalary", allSalaries.get(0));
            result.put("maxSalary", allSalaries.get(allSalaries.size() - 1));
        } else {
            result.put("minSalary", null);
            result.put("maxSalary", null);
        }
        
        return result;
    }
    
    private double roundToTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
