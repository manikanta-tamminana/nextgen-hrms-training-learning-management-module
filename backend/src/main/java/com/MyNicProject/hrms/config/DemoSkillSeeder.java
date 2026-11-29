package com.MyNicProject.hrms.config;

import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fictional job roles, skills and ratings for demonstrations. Runs only in the
 * "demo" profile, only for the demo accounts, and only while no skill exists.
 */
@Slf4j
@Component
@Profile("demo & !prod")
@Order(3)
@RequiredArgsConstructor
public class DemoSkillSeeder implements ApplicationRunner {

    private final JobRoleRepository jobRoles;
    private final SkillRepository skills;
    private final SkillRequirementRepository requirements;
    private final ModuleSkillRepository moduleSkills;
    private final EmployeeSkillRepository ratings;
    private final EmployeeRepository employees;
    private final TrainingModuleRepository modules;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Employee officer = employees.findById("DEMO-ADMIN").orElse(null);
        if (officer == null || skills.count() > 0 || jobRoles.count() > 0) {
            return;
        }
        Map<String, Skill> skill = new HashMap<>();
        skill(skill, "Cyber Security", "Digital");
        skill(skill, "Data Privacy", "Digital");
        skill(skill, "Office Automation", "Digital");
        skill(skill, "Public Procurement", "Finance");
        skill(skill, "Financial Rules", "Finance");
        skill(skill, "Right to Information", "Governance");

        teaches("Cyber Security Awareness", skill.get("Cyber Security"), 3);
        teaches("Data Privacy Compliance", skill.get("Data Privacy"), 3);
        teaches("e-Procurement & GeM", skill.get("Public Procurement"), 3);
        teaches("Financial Rules & Procedures", skill.get("Financial Rules"), 3);
        teaches("Office Automation & e-Office", skill.get("Office Automation"), 3);
        teaches("RTI Act Compliance", skill.get("Right to Information"), 3);
        teaches("Treasury Integration Systems", skill.get("Financial Rules"), 4);

        JobRole accounts = jobRole("Accounts Officer");
        JobRole field = jobRole("Field Officer");
        JobRole support = jobRole("IT Support Officer");
        JobRole records = jobRole("Records Officer");

        require(accounts, skill.get("Financial Rules"), 4, 3);
        require(accounts, skill.get("Public Procurement"), 3, 2);
        require(accounts, skill.get("Cyber Security"), 2, 2);
        require(field, skill.get("Right to Information"), 3, 3);
        require(field, skill.get("Office Automation"), 2, 1);
        require(support, skill.get("Cyber Security"), 4, 3);
        require(support, skill.get("Data Privacy"), 3, 2);
        require(support, skill.get("Office Automation"), 3, 2);
        require(records, skill.get("Data Privacy"), 3, 3);
        require(records, skill.get("Right to Information"), 2, 2);

        List<JobRole> assigned = List.of(accounts, field, support, records);
        for (int i = 0; i < assigned.size(); i++) {
            JobRole role = assigned.get(i);
            employees.findById("DEMO-10" + (i + 1)).ifPresent(employee -> employee.setJobRole(role));
        }
        rate("DEMO-101", skill.get("Financial Rules"), 4, 2, officer);
        rate("DEMO-101", skill.get("Cyber Security"), 3, null, officer);
        rate("DEMO-102", skill.get("Right to Information"), 2, 2, officer);
        rate("DEMO-103", skill.get("Cyber Security"), 4, 3, officer);
        rate("DEMO-104", skill.get("Data Privacy"), 3, null, officer);
        log.info("Demo skills created.");
    }

    private void skill(Map<String, Skill> index, String name, String category) {
        Skill skill = new Skill();
        skill.setName(name);
        skill.setCategory(category);
        index.put(name, skills.save(skill));
    }

    private JobRole jobRole(String name) {
        JobRole role = new JobRole();
        role.setName(name);
        return jobRoles.save(role);
    }

    private void teaches(String moduleName, Skill skill, int level) {
        modules.findByNameIgnoreCase(moduleName).ifPresent(module -> {
            ModuleSkill link = new ModuleSkill();
            link.setModule(module);
            link.setSkill(skill);
            link.setLevelTaught(level);
            moduleSkills.save(link);
        });
    }

    private void require(JobRole role, Skill skill, int level, int importance) {
        SkillRequirement requirement = new SkillRequirement();
        requirement.setJobRole(role);
        requirement.setSkill(skill);
        requirement.setRequiredLevel(level);
        requirement.setImportance(importance);
        requirements.save(requirement);
    }

    private void rate(String employeeId, Skill skill, Integer self, Integer verified, Employee officer) {
        employees.findById(employeeId).ifPresent(employee -> {
            EmployeeSkill rating = new EmployeeSkill();
            rating.setEmployee(employee);
            rating.setSkill(skill);
            rating.setSelfLevel(self);
            rating.setSelfRatedAt(self == null ? null : LocalDateTime.now(clock));
            if (verified != null) {
                rating.setVerifiedLevel(verified);
                rating.setVerifiedBy(officer);
                rating.setVerifiedAt(LocalDateTime.now(clock));
            }
            ratings.save(rating);
        });
    }
}
