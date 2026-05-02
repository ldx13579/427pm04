package com.employment.service;

import com.employment.entity.Industry;
import com.employment.entity.Job;
import com.employment.repository.IndustryRepository;
import com.employment.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class CareerTransitionService {
    
    @Autowired
    private JobRepository jobRepository;
    
    @Autowired
    private IndustryRepository industryRepository;
    
    private static final BigDecimal EPSILON = new BigDecimal("0.001");
    
    public Map<String, Object> getCareerTransitionMatrix(Long currentIndustryId, String currentJobTitle) {
        Map<String, Object> result = new HashMap<>();
        
        Optional<Industry> currentIndustryOpt = industryRepository.findById(currentIndustryId);
        if (!currentIndustryOpt.isPresent()) {
            result.put("error", true);
            result.put("message", "当前行业不存在，请选择有效的行业");
            result.put("matrixData", Collections.emptyList());
            result.put("targetIndustries", Collections.emptyList());
            result.put("salaryRanges", Collections.emptyList());
            result.put("matchLevels", Collections.emptyList());
            result.put("minSalary", null);
            result.put("maxSalary", null);
            return result;
        }
        
        Industry currentIndustry = currentIndustryOpt.get();
        
        IndustryStatistics currentStats = getIndustryStatistics(currentIndustryId, currentJobTitle);
        
        List<Industry> allIndustries = industryRepository.findAll();
        
        List<TargetIndustryAnalysis> targetAnalyses = new ArrayList<>();
        
        for (Industry targetIndustry : allIndustries) {
            if (targetIndustry.getId().equals(currentIndustryId)) {
                continue;
            }
            
            TargetIndustryAnalysis analysis = analyzeTargetIndustry(
                currentIndustry, 
                currentStats, 
                targetIndustry, 
                currentJobTitle
            );
            targetAnalyses.add(analysis);
        }
        
        if (targetAnalyses.isEmpty()) {
            result.put("error", true);
            result.put("message", "没有其他行业数据可用于分析");
            result.put("matrixData", Collections.emptyList());
            result.put("targetIndustries", Collections.emptyList());
            result.put("salaryRanges", Collections.emptyList());
            result.put("matchLevels", Collections.emptyList());
            result.put("minSalary", currentStats.minSalary);
            result.put("maxSalary", currentStats.maxSalary);
            return result;
        }
        
        MatrixData matrixData = buildMatrix(targetAnalyses, currentStats);
        
        result.put("error", false);
        result.put("currentIndustry", currentIndustry.getName());
        result.put("currentIndustryId", currentIndustryId);
        result.put("currentJobTitle", currentJobTitle != null ? currentJobTitle : "未指定");
        result.put("currentIndustrySalary", currentStats.averageSalary);
        result.put("currentIndustryJobCount", currentStats.jobCount);
        result.put("minSalary", currentStats.minSalary);
        result.put("maxSalary", currentStats.maxSalary);
        
        result.put("matrixData", matrixData.cells);
        result.put("targetIndustries", matrixData.industryNames);
        result.put("salaryRanges", matrixData.salaryRanges);
        result.put("matchLevels", matrixData.matchLevels);
        
        result.put("topRecommendations", getTopRecommendations(targetAnalyses, 5));
        
        result.put("analysisSummary", generateSummary(currentIndustry, currentStats, targetAnalyses));
        
        return result;
    }
    
    private IndustryStatistics getIndustryStatistics(Long industryId, String jobTitle) {
        IndustryStatistics stats = new IndustryStatistics();
        
        List<Job> jobs;
        if (jobTitle != null && !jobTitle.trim().isEmpty()) {
            jobs = jobRepository.findByJobTitleAndConditions(jobTitle.trim(), null, null, null);
            jobs = jobs.stream()
                .filter(j -> j.getIndustry() != null && j.getIndustry().getId().equals(industryId))
                .toList();
        } else {
            jobs = jobRepository.findByIndustryId(industryId);
        }
        
        stats.jobCount = jobs.size();
        
        List<BigDecimal> salaries = new ArrayList<>();
        for (Job job : jobs) {
            if (job.getAverageSalary().compareTo(BigDecimal.ZERO) > 0) {
                salaries.add(job.getAverageSalary());
            }
        }
        
        if (!salaries.isEmpty()) {
            Collections.sort(salaries);
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal s : salaries) {
                sum = sum.add(s);
            }
            stats.averageSalary = sum.divide(BigDecimal.valueOf(salaries.size()), 2, RoundingMode.HALF_UP);
            stats.medianSalary = salaries.get(salaries.size() / 2);
            stats.minSalary = salaries.get(0);
            stats.maxSalary = salaries.get(salaries.size() - 1);
        } else {
            stats.averageSalary = BigDecimal.ZERO;
            stats.medianSalary = BigDecimal.ZERO;
            stats.minSalary = null;
            stats.maxSalary = null;
        }
        
        return stats;
    }
    
    private TargetIndustryAnalysis analyzeTargetIndustry(Industry currentIndustry, 
                                                          IndustryStatistics currentStats,
                                                          Industry targetIndustry,
                                                          String currentJobTitle) {
        TargetIndustryAnalysis analysis = new TargetIndustryAnalysis();
        analysis.industryId = targetIndustry.getId();
        analysis.industryName = targetIndustry.getName();
        
        List<Job> targetJobs = jobRepository.findByIndustryId(targetIndustry.getId());
        analysis.targetJobCount = targetJobs.size();
        
        if (targetJobs.isEmpty()) {
            analysis.matchScore = 0.0;
            analysis.matchLevel = "极低";
            analysis.salaryChangePercent = 0.0;
            analysis.salaryRangeType = "持平";
            analysis.salaryDiff = BigDecimal.ZERO;
            analysis.avgTargetSalary = BigDecimal.ZERO;
            return analysis;
        }
        
        IndustryStatistics targetStats = getIndustryStatistics(targetIndustry.getId(), currentJobTitle);
        analysis.avgTargetSalary = targetStats.averageSalary;
        
        double matchScore = calculateMatchScore(currentIndustry, targetIndustry, currentJobTitle);
        analysis.matchScore = matchScore;
        
        if (matchScore >= 70) {
            analysis.matchLevel = "高匹配";
        } else if (matchScore >= 40) {
            analysis.matchLevel = "中等匹配";
        } else if (matchScore >= 20) {
            analysis.matchLevel = "低匹配";
        } else {
            analysis.matchLevel = "极低匹配";
        }
        
        if (currentStats.averageSalary.compareTo(EPSILON) > 0 && 
            targetStats.averageSalary.compareTo(EPSILON) > 0) {
            BigDecimal diff = targetStats.averageSalary.subtract(currentStats.averageSalary);
            analysis.salaryDiff = diff;
            analysis.salaryChangePercent = diff.divide(currentStats.averageSalary, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).doubleValue();
            
            if (analysis.salaryChangePercent > 20) {
                analysis.salaryRangeType = "大幅上涨";
            } else if (analysis.salaryChangePercent > 5) {
                analysis.salaryRangeType = "小幅上涨";
            } else if (analysis.salaryChangePercent > -5) {
                analysis.salaryRangeType = "基本持平";
            } else if (analysis.salaryChangePercent > -20) {
                analysis.salaryRangeType = "小幅下降";
            } else {
                analysis.salaryRangeType = "大幅下降";
            }
        } else {
            analysis.salaryChangePercent = 0.0;
            analysis.salaryRangeType = "数据不足";
            analysis.salaryDiff = BigDecimal.ZERO;
        }
        
        return analysis;
    }
    
    private double calculateMatchScore(Industry currentIndustry, Industry targetIndustry, 
                                         String currentJobTitle) {
        double score = 50.0;
        
        if (currentIndustry.getCategory() != null && targetIndustry.getCategory() != null) {
            if (currentIndustry.getCategory().equals(targetIndustry.getCategory())) {
                score += 20.0;
            }
        }
        
        String currentName = currentIndustry.getName().toLowerCase();
        String targetName = targetIndustry.getName().toLowerCase();
        
        if (currentName.contains("互联网") && targetName.contains("互联网")) {
            score += 15.0;
        }
        if (currentName.contains("金融") && targetName.contains("金融")) {
            score += 15.0;
        }
        if (currentName.contains("教育") && targetName.contains("教育")) {
            score += 15.0;
        }
        if (currentName.contains("医疗") && targetName.contains("医疗")) {
            score += 15.0;
        }
        
        if (currentName.contains("科技") || targetName.contains("科技")) {
            score += 5.0;
        }
        if (currentName.contains("数据") || targetName.contains("数据")) {
            score += 5.0;
        }
        
        return Math.min(100.0, Math.max(0.0, score));
    }
    
    private MatrixData buildMatrix(List<TargetIndustryAnalysis> analyses, 
                                     IndustryStatistics currentStats) {
        MatrixData data = new MatrixData();
        
        List<String> industryNames = new ArrayList<>();
        List<MatrixCell> cells = new ArrayList<>();
        
        for (TargetIndustryAnalysis analysis : analyses) {
            industryNames.add(analysis.industryName);
            
            MatrixCell cell = new MatrixCell();
            cell.industryId = analysis.industryId;
            cell.industryName = analysis.industryName;
            cell.matchScore = analysis.matchScore;
            cell.matchLevel = analysis.matchLevel;
            cell.salaryChangePercent = analysis.salaryChangePercent;
            cell.salaryRangeType = analysis.salaryRangeType;
            cell.avgTargetSalary = analysis.avgTargetSalary;
            cell.targetJobCount = analysis.targetJobCount;
            
            cell.color = calculateCellColor(analysis.matchScore, analysis.salaryChangePercent);
            
            cells.add(cell);
        }
        
        data.industryNames = industryNames;
        data.cells = cells;
        
        data.salaryRanges = Arrays.asList(
            "大幅上涨 (>20%)",
            "小幅上涨 (5%-20%)",
            "基本持平 (-5%-5%)",
            "小幅下降 (-20%-5%)",
            "大幅下降 (<-20%)"
        );
        
        data.matchLevels = Arrays.asList("低匹配", "中等匹配", "高匹配");
        
        return data;
    }
    
    private String calculateCellColor(double matchScore, double salaryChange) {
        if (matchScore >= 60 && salaryChange >= 10) {
            return "#4caf50";
        } else if (matchScore >= 40 && salaryChange >= 0) {
            return "#8bc34a";
        } else if (matchScore >= 40 || salaryChange >= 0) {
            return "#ffc107";
        } else if (matchScore >= 20 || salaryChange >= -10) {
            return "#ff9800";
        } else {
            return "#f44336";
        }
    }
    
    private List<Map<String, Object>> getTopRecommendations(List<TargetIndustryAnalysis> analyses, int limit) {
        List<TargetIndustryAnalysis> sorted = new ArrayList<>(analyses);
        sorted.sort((a, b) -> {
            double scoreA = a.matchScore + a.salaryChangePercent * 0.5;
            double scoreB = b.matchScore + b.salaryChangePercent * 0.5;
            return Double.compare(scoreB, scoreA);
        });
        
        List<Map<String, Object>> recommendations = new ArrayList<>();
        for (int i = 0; i < Math.min(limit, sorted.size()); i++) {
            TargetIndustryAnalysis analysis = sorted.get(i);
            Map<String, Object> rec = new HashMap<>();
            rec.put("rank", i + 1);
            rec.put("industryId", analysis.industryId);
            rec.put("industryName", analysis.industryName);
            rec.put("matchScore", analysis.matchScore);
            rec.put("matchLevel", analysis.matchLevel);
            rec.put("salaryChangePercent", roundToTwoDecimals(analysis.salaryChangePercent));
            rec.put("salaryRangeType", analysis.salaryRangeType);
            rec.put("avgTargetSalary", analysis.avgTargetSalary);
            rec.put("targetJobCount", analysis.targetJobCount);
            recommendations.add(rec);
        }
        
        return recommendations;
    }
    
    private String generateSummary(Industry currentIndustry, IndustryStatistics currentStats,
                                    List<TargetIndustryAnalysis> analyses) {
        StringBuilder summary = new StringBuilder();
        
        summary.append("根据对当前行业「").append(currentIndustry.getName()).append("」的分析，");
        
        long highMatchCount = analyses.stream().filter(a -> a.matchScore >= 60).count();
        long positiveSalaryCount = analyses.stream().filter(a -> a.salaryChangePercent > 5).count();
        
        if (highMatchCount > 0) {
            summary.append("发现有 ").append(highMatchCount).append(" 个高匹配度的转行机会。");
        }
        
        if (positiveSalaryCount > 0) {
            summary.append("其中 ").append(positiveSalaryCount).append(" 个行业具有薪资上涨潜力。");
        }
        
        if (highMatchCount == 0 && positiveSalaryCount == 0) {
            summary.append("当前市场转行机会有限，建议在本行业深耕或提升技能。");
        }
        
        return summary.toString();
    }
    
    private double roundToTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
    
    private static class IndustryStatistics {
        int jobCount;
        BigDecimal averageSalary;
        BigDecimal medianSalary;
        BigDecimal minSalary;
        BigDecimal maxSalary;
    }
    
    private static class TargetIndustryAnalysis {
        Long industryId;
        String industryName;
        int targetJobCount;
        double matchScore;
        String matchLevel;
        double salaryChangePercent;
        String salaryRangeType;
        BigDecimal salaryDiff;
        BigDecimal avgTargetSalary;
    }
    
    private static class MatrixData {
        List<String> industryNames;
        List<MatrixCell> cells;
        List<String> salaryRanges;
        List<String> matchLevels;
    }
    
    private static class MatrixCell {
        Long industryId;
        String industryName;
        double matchScore;
        String matchLevel;
        double salaryChangePercent;
        String salaryRangeType;
        BigDecimal avgTargetSalary;
        int targetJobCount;
        String color;
    }
}
