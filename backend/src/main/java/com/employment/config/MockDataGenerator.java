package com.employment.config;

import com.employment.entity.City;
import com.employment.entity.Industry;
import com.employment.entity.Job;
import com.employment.entity.Skill;
import com.employment.repository.CityRepository;
import com.employment.repository.IndustryRepository;
import com.employment.repository.JobRepository;
import com.employment.repository.SkillRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class MockDataGenerator implements CommandLineRunner {
    
    @Autowired
    private IndustryRepository industryRepository;
    
    @Autowired
    private CityRepository cityRepository;
    
    @Autowired
    private SkillRepository skillRepository;
    
    @Autowired
    private JobRepository jobRepository;
    
    private Random random = new Random();
    
    @Override
    public void run(String... args) throws Exception {
        if (industryRepository.count() == 0) {
            generateIndustries();
        }
        
        if (cityRepository.count() == 0) {
            generateCities();
        }
        
        if (skillRepository.count() == 0) {
            generateSkills();
        }
        
        if (jobRepository.count() < 100) {
            generateJobs(500);
        }
    }
    
    private void generateIndustries() {
        String[][] industries = {
            {"互联网/电子商务", "IT", "互联网相关产业"},
            {"金融/投资", "FINANCE", "金融服务领域"},
            {"教育/培训", "EDUCATION", "教育培训行业"},
            {"医疗/健康", "HEALTHCARE", "医疗健康行业"},
            {"房地产", "REAL_ESTATE", "房地产开发与服务"},
            {"制造业", "MANUFACTURING", "制造业领域"},
            {"零售/电商", "RETAIL", "零售与电子商务"},
            {"物流/运输", "LOGISTICS", "物流与运输行业"},
            {"传媒/广告", "MEDIA", "传媒广告行业"},
            {"咨询/服务", "CONSULTING", "咨询服务行业"}
        };
        
        for (String[] ind : industries) {
            Industry industry = new Industry();
            industry.setName(ind[0]);
            industry.setCode(ind[1]);
            industry.setCategory(ind[1]);
            industry.setDescription(ind[2]);
            industryRepository.save(industry);
        }
    }
    
    private void generateCities() {
        Object[][] cities = {
            {"北京", "北京", "华北", "一线", new BigDecimal("39.9042"), new BigDecimal("116.4074")},
            {"上海", "上海", "华东", "一线", new BigDecimal("31.2304"), new BigDecimal("121.4737")},
            {"广州", "广东", "华南", "一线", new BigDecimal("23.1291"), new BigDecimal("113.2644")},
            {"深圳", "广东", "华南", "一线", new BigDecimal("22.5431"), new BigDecimal("114.0579")},
            {"杭州", "浙江", "华东", "新一线", new BigDecimal("30.2741"), new BigDecimal("120.1551")},
            {"南京", "江苏", "华东", "新一线", new BigDecimal("32.0603"), new BigDecimal("118.7969")},
            {"成都", "四川", "西南", "新一线", new BigDecimal("30.5728"), new BigDecimal("104.0668")},
            {"武汉", "湖北", "华中", "新一线", new BigDecimal("30.5928"), new BigDecimal("114.3055")},
            {"西安", "陕西", "西北", "新一线", new BigDecimal("34.3416"), new BigDecimal("108.9398")},
            {"重庆", "重庆", "西南", "新一线", new BigDecimal("29.4316"), new BigDecimal("106.9123")},
            {"苏州", "江苏", "华东", "二线", new BigDecimal("31.2990"), new BigDecimal("120.5853")},
            {"天津", "天津", "华北", "新一线", new BigDecimal("39.0842"), new BigDecimal("117.2009")},
            {"长沙", "湖南", "华中", "新一线", new BigDecimal("28.2282"), new BigDecimal("112.9388")},
            {"郑州", "河南", "华中", "新一线", new BigDecimal("34.7466"), new BigDecimal("113.6254")},
            {"东莞", "广东", "华南", "新一线", new BigDecimal("23.0207"), new BigDecimal("113.7518")}
        };
        
        for (Object[] city : cities) {
            City c = new City();
            c.setName((String) city[0]);
            c.setProvince((String) city[1]);
            c.setRegion((String) city[2]);
            c.setCityLevel((String) city[3]);
            c.setLatitude((BigDecimal) city[4]);
            c.setLongitude((BigDecimal) city[5]);
            cityRepository.save(c);
        }
    }
    
    private void generateSkills() {
        String[][] skills = {
            {"Java", "编程语言", "Java编程语言"},
            {"Python", "编程语言", "Python编程语言"},
            {"JavaScript", "编程语言", "JavaScript编程语言"},
            {"C++", "编程语言", "C++编程语言"},
            {"Go", "编程语言", "Go编程语言"},
            {"React", "前端框架", "React前端框架"},
            {"Vue", "前端框架", "Vue前端框架"},
            {"Angular", "前端框架", "Angular前端框架"},
            {"Spring Boot", "后端框架", "Spring Boot框架"},
            {"Django", "后端框架", "Django框架"},
            {"Flask", "后端框架", "Flask框架"},
            {"MySQL", "数据库", "MySQL数据库"},
            {"PostgreSQL", "数据库", "PostgreSQL数据库"},
            {"MongoDB", "数据库", "MongoDB数据库"},
            {"Redis", "数据库", "Redis缓存数据库"},
            {"Oracle", "数据库", "Oracle数据库"},
            {"Hadoop", "大数据", "Hadoop大数据平台"},
            {"Spark", "大数据", "Spark计算引擎"},
            {"Hive", "大数据", "Hive数据仓库"},
            {"Kafka", "大数据", "Kafka消息队列"},
            {"Flink", "大数据", "Flink实时计算"},
            {"Docker", "容器化", "Docker容器技术"},
            {"Kubernetes", "容器化", "Kubernetes容器编排"},
            {"AWS", "云计算", "AWS云服务"},
            {"阿里云", "云计算", "阿里云服务"},
            {"机器学习", "人工智能", "机器学习技术"},
            {"深度学习", "人工智能", "深度学习技术"},
            {"NLP", "人工智能", "自然语言处理"},
            {"计算机视觉", "人工智能", "计算机视觉技术"},
            {"SQL", "数据库", "结构化查询语言"},
            {"Linux", "操作系统", "Linux操作系统"},
            {"Git", "版本控制", "Git版本控制"},
            {"REST API", "API设计", "RESTful API设计"},
            {"微服务", "架构", "微服务架构"},
            {"DevOps", "运维", "DevOps开发运维"}
        };
        
        for (String[] skill : skills) {
            Skill s = new Skill();
            s.setName(skill[0]);
            s.setCategory(skill[1]);
            s.setDescription(skill[2]);
            skillRepository.save(s);
        }
    }
    
    private void generateJobs(int count) {
        List<Industry> industries = industryRepository.findAll();
        List<City> cities = cityRepository.findAll();
        List<Skill> skills = skillRepository.findAll();
        
        String[] jobTitles = {
            "Java开发工程师", "Python开发工程师", "前端开发工程师", "后端开发工程师",
            "全栈开发工程师", "数据分析师", "数据科学家", "机器学习工程师",
            "算法工程师", "产品经理", "UI设计师", "UX设计师",
            "运维工程师", "测试工程师", "架构师", "技术总监",
            "金融分析师", "投资顾问", "会计", "审计师",
            "教师", "培训讲师", "教育顾问", "医生",
            "护士", "医药代表", "销售经理", "客户经理",
            "市场专员", "品牌经理", "运营专员", "产品运营"
        };
        
        String[] educations = {"大专", "本科", "硕士", "博士"};
        String[] workTypes = {"全职", "兼职", "实习", "远程"};
        String[] companies = {
            "阿里巴巴", "腾讯", "百度", "字节跳动", "美团",
            "京东", "网易", "小米", "华为", "OPPO",
            "vivo", "滴滴出行", "携程", "拼多多", "快手",
            "B站", "知乎", "豆瓣", "平安科技", "招商银行"
        };
        
        for (int i = 0; i < count; i++) {
            Job job = new Job();
            job.setJobTitle(jobTitles[random.nextInt(jobTitles.length)]);
            job.setCompany(companies[random.nextInt(companies.length)]);
            job.setIndustry(industries.get(random.nextInt(industries.size())));
            job.setCity(cities.get(random.nextInt(cities.size())));
            
            int baseSalary = 8000 + random.nextInt(40000);
            job.setMinSalary(new BigDecimal(baseSalary).setScale(2, RoundingMode.HALF_UP));
            job.setMaxSalary(new BigDecimal(baseSalary + 5000 + random.nextInt(15000)).setScale(2, RoundingMode.HALF_UP));
            
            job.setEducationRequired(educations[random.nextInt(educations.length)]);
            job.setExperienceRequired(random.nextInt(10));
            job.setWorkType(workTypes[random.nextInt(workTypes.length)]);
            
            int daysAgo = random.nextInt(365);
            job.setPublishDate(LocalDateTime.now().minusDays(daysAgo));
            
            job.setApplyCount(random.nextInt(200));
            job.setViewCount(100 + random.nextInt(500));
            job.setDescription("这是一个" + job.getJobTitle() + "岗位，负责公司核心业务的开发与维护。");
            
            int skillCount = 2 + random.nextInt(5);
            Set<Skill> jobSkills = new HashSet<>();
            for (int j = 0; j < skillCount; j++) {
                jobSkills.add(skills.get(random.nextInt(skills.size())));
            }
            job.setSkills(jobSkills);
            
            jobRepository.save(job);
        }
    }
}
