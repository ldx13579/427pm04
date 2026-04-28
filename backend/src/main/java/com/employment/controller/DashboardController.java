package com.employment.controller;

import com.employment.entity.Industry;
import com.employment.entity.City;
import com.employment.entity.Job;
import com.employment.repository.IndustryRepository;
import com.employment.repository.CityRepository;
import com.employment.repository.JobRepository;
import com.employment.repository.SkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/dashboard")
@CrossOrigin(origins = "*")
public class DashboardController {
    
    @Autowired
    private IndustryRepository industryRepository;
    
    @Autowired
    private CityRepository cityRepository;
    
    @Autowired
    private JobRepository jobRepository;
    
    @Autowired
    private SkillRepository skillRepository;
    
    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getOverview() {
        Map<String, Object> overview = new HashMap<>();
        
        long totalJobs = jobRepository.count();
        long totalIndustries = industryRepository.count();
        long totalCities = cityRepository.count();
        long totalSkills = skillRepository.count();
        
        List<Object[]> educationStats = jobRepository.countByEducation();
        List<Map<String, Object>> educationDistribution = new ArrayList<>();
        for (Object[] stat : educationStats) {
            Map<String, Object> item = new HashMap<>();
            item.put("education", stat[0]);
            item.put("count", stat[1]);
            educationDistribution.add(item);
        }
        
        List<Industry> industries = industryRepository.findAll();
        List<Map<String, Object>> industryRank = new ArrayList<>();
        for (Industry industry : industries) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", industry.getId());
            item.put("name", industry.getName());
            item.put("jobCount", jobRepository.countByIndustryId(industry.getId()));
            industryRank.add(item);
        }
        industryRank.sort((a, b) -> Long.compare((Long) b.get("jobCount"), (Long) a.get("jobCount")));
        
        List<City> cities = cityRepository.findAll();
        List<Map<String, Object>> cityHeatMap = new ArrayList<>();
        for (City city : cities) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", city.getId());
            item.put("name", city.getName());
            item.put("province", city.getProvince());
            item.put("jobCount", jobRepository.countByCityId(city.getId()));
            item.put("latitude", city.getLatitude());
            item.put("longitude", city.getLongitude());
            cityHeatMap.add(item);
        }
        cityHeatMap.sort((a, b) -> Long.compare((Long) b.get("jobCount"), (Long) a.get("jobCount")));
        
        List<Object[]> popularSkills = skillRepository.findPopularSkills();
        List<Map<String, Object>> skillWordCloud = new ArrayList<>();
        for (Object[] skill : popularSkills) {
            Map<String, Object> item = new HashMap<>();
            item.put("name", ((com.employment.entity.Skill) skill[0]).getName());
            item.put("count", skill[1]);
            skillWordCloud.add(item);
        }
        
        overview.put("totalJobs", totalJobs);
        overview.put("totalIndustries", totalIndustries);
        overview.put("totalCities", totalCities);
        overview.put("totalSkills", totalSkills);
        overview.put("educationDistribution", educationDistribution);
        overview.put("industryRank", industryRank);
        overview.put("cityHeatMap", cityHeatMap);
        overview.put("skillWordCloud", skillWordCloud);
        
        return ResponseEntity.ok(overview);
    }
    
    @GetMapping("/industries")
    public ResponseEntity<List<Industry>> getAllIndustries() {
        List<Industry> industries = industryRepository.findAll();
        return ResponseEntity.ok(industries);
    }
    
    @GetMapping("/cities")
    public ResponseEntity<List<City>> getAllCities() {
        List<City> cities = cityRepository.findAll();
        return ResponseEntity.ok(cities);
    }
}
