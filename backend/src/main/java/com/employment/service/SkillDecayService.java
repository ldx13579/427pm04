package com.employment.service;

import com.employment.entity.Job;
import com.employment.repository.JobRepository;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SkillDecayService {
    
    @Autowired
    private JobRepository jobRepository;
    
    private static final int YEARS_TO_ANALYZE = 5;
    private static final double EPSILON = 0.001;
    private static final double TARGET_DECAY = 0.5;
    
    public Map<String, Object> analyzeSkillDecay(String skillName) {
        Map<String, Object> result = new HashMap<>();
        
        if (skillName == null || skillName.trim().isEmpty()) {
            result.put("error", true);
            result.put("message", "请输入技能名称");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            result.put("skillName", skillName);
            result.put("decayCurve", Collections.emptyList());
            result.put("decayTo50PercentYear", null);
            result.put("recommendedSkills", Collections.emptyList());
            result.put("currentTrend", "未知");
            return result;
        }
        
        skillName = skillName.trim();
        
        Map<Integer, Long> yearlyCounts = getSkillYearlyCounts(skillName);
        
        if (yearlyCounts.isEmpty()) {
            result.put("error", true);
            result.put("message", "未找到该技能相关的岗位数据");
            result.put("skillName", skillName);
            result.put("decayCurve", Collections.emptyList());
            result.put("decayTo50PercentYear", null);
            result.put("recommendedSkills", Collections.emptyList());
            result.put("currentTrend", "无数据");
            result.put("minSalary", null);
            result.put("maxSalary", null);
            return result;
        }
        
        List<Map<String, Object>> decayCurve = buildDecayCurve(yearlyCounts);
        
        DecayAnalysis analysis = calculateDecayTrend(yearlyCounts);
        
        Integer decayYear = predictDecayTo50Percent(yearlyCounts, analysis);
        
        List<Map<String, Object>> recommendedSkills = findRecommendedSkills(skillName);
        
        String currentTrend;
        if (analysis.decayRate > 0.1) {
            currentTrend = "快速衰退";
        } else if (analysis.decayRate > 0) {
            currentTrend = "缓慢衰退";
        } else if (analysis.decayRate > -0.1) {
            currentTrend = "保持稳定";
        } else {
            currentTrend = "持续增长";
        }
        
        List<Job> relatedJobs = jobRepository.findBySkillNameContaining(skillName);
        BigDecimal minSalary = null;
        BigDecimal maxSalary = null;
        
        if (!relatedJobs.isEmpty()) {
            for (Job job : relatedJobs) {
                if (job.getMinSalary() != null && job.getMinSalary().compareTo(BigDecimal.ZERO) > 0) {
                    if (minSalary == null || job.getMinSalary().compareTo(minSalary) < 0) {
                        minSalary = job.getMinSalary();
                    }
                }
                if (job.getMaxSalary() != null && job.getMaxSalary().compareTo(BigDecimal.ZERO) > 0) {
                    if (maxSalary == null || job.getMaxSalary().compareTo(maxSalary) > 0) {
                        maxSalary = job.getMaxSalary();
                    }
                }
            }
        }
        
        result.put("skillName", skillName);
        result.put("totalRelatedJobs", relatedJobs.size());
        result.put("decayCurve", decayCurve);
        result.put("decayRate", roundToTwoDecimals(analysis.decayRate * 100));
        result.put("currentTrend", currentTrend);
        result.put("decayTo50PercentYear", decayYear);
        result.put("recommendedSkills", recommendedSkills);
        result.put("analysisYearsAnalyzed", yearlyCounts.size());
        result.put("minSalary", minSalary);
        result.put("maxSalary", maxSalary);
        result.put("peakYear", analysis.peakYear);
        result.put("peakCount", analysis.peakCount);
        result.put("error", false);
        
        return result;
    }
    
    private Map<Integer, Long> getSkillYearlyCounts(String skillName) {
        Map<Integer, Long> yearlyCounts = new TreeMap<>();
        LocalDateTime now = LocalDateTime.now();
        
        for (int i = 0; i < YEARS_TO_ANALYZE; i++) {
            int year = now.getYear() - i;
            LocalDateTime startDate = LocalDateTime.of(year, 1, 1, 0, 0);
            LocalDateTime endDate = LocalDateTime.of(year + 1, 1, 1, 0, 0);
            
            Long count = jobRepository.countSkillByNameAndDateRange(skillName, startDate, endDate);
            
            if (count == null || count == 0) {
                List<Job> jobs = jobRepository.findBySkillNameContaining(skillName);
                count = jobs.stream()
                    .filter(j -> j.getPublishDate() != null && 
                                  j.getPublishDate().getYear() == year)
                    .count();
            }
            
            if (count > 0) {
                yearlyCounts.put(year, count);
            }
        }
        
        if (yearlyCounts.isEmpty()) {
            List<Job> allJobs = jobRepository.findBySkillNameContaining(skillName);
            if (!allJobs.isEmpty()) {
                for (Job job : allJobs) {
                    if (job.getPublishDate() != null) {
                        int year = job.getPublishDate().getYear();
                        yearlyCounts.merge(year, 1L, Long::sum);
                    }
                }
            }
        }
        
        return yearlyCounts;
    }
    
    private List<Map<String, Object>> buildDecayCurve(Map<Integer, Long> yearlyCounts) {
        List<Map<String, Object>> curve = new ArrayList<>();
        
        List<Integer> years = new ArrayList<>(yearlyCounts.keySet());
        if (years.isEmpty()) {
            return curve;
        }
        
        long maxCount = Collections.max(yearlyCounts.values());
        
        for (Integer year : years) {
            long count = yearlyCounts.get(year);
            double percentage = maxCount > 0 ? (double) count / maxCount * 100 : 0;
            
            Map<String, Object> item = new HashMap<>();
            item.put("year", year);
            item.put("count", count);
            item.put("percentageOfPeak", roundToTwoDecimals(percentage));
            curve.add(item);
        }
        
        return curve;
    }
    
    private DecayAnalysis calculateDecayTrend(Map<Integer, Long> yearlyCounts) {
        DecayAnalysis analysis = new DecayAnalysis();
        
        if (yearlyCounts.size() < 2) {
            analysis.decayRate = 0;
            analysis.peakYear = yearlyCounts.keySet().iterator().next();
            analysis.peakCount = yearlyCounts.values().iterator().next();
            return analysis;
        }
        
        List<Integer> years = new ArrayList<>(yearlyCounts.keySet());
        Collections.sort(years);
        
        long maxCount = 0;
        int peakYear = years.get(0);
        for (Map.Entry<Integer, Long> entry : yearlyCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                peakYear = entry.getKey();
            }
        }
        
        analysis.peakYear = peakYear;
        analysis.peakCount = maxCount;
        
        SimpleRegression regression = new SimpleRegression();
        for (int i = 0; i < years.size(); i++) {
            regression.addData(years.get(i), yearlyCounts.get(years.get(i)));
        }
        
        double slope = regression.getSlope();
        analysis.decayRate = -slope / maxCount;
        
        return analysis;
    }
    
    private Integer predictDecayTo50Percent(Map<Integer, Long> yearlyCounts, DecayAnalysis analysis) {
        if (yearlyCounts.size() < 2) {
            return null;
        }
        
        if (analysis.decayRate <= 0) {
            return null;
        }
        
        List<Integer> years = new ArrayList<>(yearlyCounts.keySet());
        Collections.sort(years);
        
        int currentYear = LocalDateTime.now().getYear();
        double currentPercentage = 100.0;
        
        int peakIndex = -1;
        for (int i = 0; i < years.size(); i++) {
            if (years.get(i).equals(analysis.peakYear)) {
                peakIndex = i;
                break;
            }
        }
        
        if (peakIndex >= 0 && peakIndex < years.size() - 1) {
            long peakCount = analysis.peakCount;
            long latestCount = yearlyCounts.get(years.get(years.size() - 1));
            currentPercentage = (double) latestCount / peakCount * 100;
            
            int yearsSincePeak = years.get(years.size() - 1) - analysis.peakYear;
            if (yearsSincePeak > 0) {
                double decayPerYear = (100.0 - currentPercentage) / yearsSincePeak;
                
                if (currentPercentage > 50 && decayPerYear > 0) {
                    double yearsNeeded = (currentPercentage - 50.0) / decayPerYear;
                    int predictedYear = currentYear + (int) Math.ceil(yearsNeeded);
                    
                    if (predictedYear > currentYear && predictedYear < currentYear + 50) {
                        return predictedYear;
                    }
                }
            }
        }
        
        return null;
    }
    
    private List<Map<String, Object>> findRecommendedSkills(String targetSkillName) {
        List<Map<String, Object>> recommendations = new ArrayList<>();
        
        List<Object[]> coOccurringSkills = jobRepository.findSkillsInSameJobs(targetSkillName);
        
        if (coOccurringSkills != null && !coOccurringSkills.isEmpty()) {
            int count = 0;
            for (Object[] skill : coOccurringSkills) {
                String name = (String) skill[1];
                String category = (String) skill[2];
                Long coCount = (Long) skill[3];
                
                if (name == null || name.equalsIgnoreCase(targetSkillName)) {
                    continue;
                }
                
                if (coCount != null && coCount > 0) {
                    Map<String, Object> rec = new HashMap<>();
                    rec.put("name", name);
                    rec.put("category", category);
                    rec.put("jobCount", coCount);
                    rec.put("reason", "技能共生推荐（与" + targetSkillName + "共现" + coCount + "次）");
                    rec.put("coOccurrenceCount", coCount);
                    rec.put("recommendationType", "共生网络");
                    recommendations.add(rec);
                    count++;
                }
                
                if (count >= 6) {
                    break;
                }
            }
        }
        
        if (recommendations.size() < 8) {
            List<Object[]> allSkills = jobRepository.countAllSkillsWithCategory();
            
            String targetCategory = null;
            for (Object[] skill : allSkills) {
                String name = (String) skill[1];
                if (name != null && name.equalsIgnoreCase(targetSkillName)) {
                    targetCategory = (String) skill[2];
                    break;
                }
            }
            
            int remaining = 8 - recommendations.size();
            int count = 0;
            for (Object[] skill : allSkills) {
                String name = (String) skill[1];
                String category = (String) skill[2];
                Long skillCount = (Long) skill[3];
                
                if (name == null || name.equalsIgnoreCase(targetSkillName)) {
                    continue;
                }
                
                boolean alreadyAdded = false;
                for (Map<String, Object> rec : recommendations) {
                    if (name.equalsIgnoreCase((String) rec.get("name"))) {
                        alreadyAdded = true;
                        break;
                    }
                }
                if (alreadyAdded) {
                    continue;
                }
                
                boolean isRelated = false;
                String reason = "市场热门技能";
                if (targetCategory != null && category != null && category.equals(targetCategory)) {
                    isRelated = true;
                    reason = "同类别热门技能";
                } else {
                    isRelated = count < 4;
                }
                
                if (isRelated && skillCount != null && skillCount > 0) {
                    Map<String, Object> rec = new HashMap<>();
                    rec.put("name", name);
                    rec.put("category", category);
                    rec.put("jobCount", skillCount);
                    rec.put("reason", reason);
                    rec.put("recommendationType", "类别/热门");
                    recommendations.add(rec);
                    count++;
                }
                
                if (count >= remaining) {
                    break;
                }
            }
        }
        
        return recommendations;
    }
    
    private double roundToTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
    
    private static class DecayAnalysis {
        double decayRate;
        int peakYear;
        long peakCount;
    }
}
