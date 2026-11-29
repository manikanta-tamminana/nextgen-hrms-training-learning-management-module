package com.MyNicProject.hrms.config;

import com.MyNicProject.hrms.entity.ModulePrerequisite;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import com.MyNicProject.hrms.repository.ModulePrerequisiteRepository;
import com.MyNicProject.hrms.repository.TrainingModuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * Invented course descriptions and prerequisites for demonstrations. Fills only
 * empty descriptions, and adds prerequisites only while there are none.
 */
@Slf4j
@Component
@Profile("demo & !prod")
@Order(5)
@RequiredArgsConstructor
public class DemoCourseSeeder implements ApplicationRunner {

    private static final Map<String, String> DESCRIPTIONS = Map.of(
            "Cyber Security Awareness",
            "Recognising phishing, using strong passwords and reporting security incidents.",
            "Data Privacy Compliance",
            "Handling personal data: lawful use, limits on sharing, safe storage and reporting a breach.",
            "e-Procurement & GeM",
            "Buying goods and services online, including tenders and the Government e-Marketplace.",
            "Financial Rules & Procedures",
            "Core rules for budgets, sanctions, payments and keeping accounts.",
            "Leave & Attendance Rules",
            "Types of leave, how to apply and how attendance is recorded.",
            "Office Automation & e-Office",
            "Creating, routing and tracking files and documents electronically.",
            "RTI Act Compliance",
            "Receiving information requests, time limits, exemptions and appeals.",
            "Treasury Integration Systems",
            "Advanced treasury work: bill processing, reconciliation and links between financial systems.");

    private final EmployeeRepository employees;
    private final TrainingModuleRepository modules;
    private final ModulePrerequisiteRepository prerequisites;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!employees.existsById("DEMO-ADMIN")) {
            return;
        }
        DESCRIPTIONS.forEach((name, description) -> modules.findByNameIgnoreCase(name)
                .filter(module -> module.getDescription() == null || module.getDescription().isBlank())
                .ifPresent(module -> module.setDescription(description)));
        if (prerequisites.count() > 0) {
            return;
        }
        require("Treasury Integration Systems", "Financial Rules & Procedures");
        require("e-Procurement & GeM", "Financial Rules & Procedures");
        require("Data Privacy Compliance", "Cyber Security Awareness");
        log.info("Demo course prerequisites created.");
    }

    private void require(String moduleName, String firstName) {
        modules.findByNameIgnoreCase(moduleName).ifPresent(module ->
                modules.findByNameIgnoreCase(firstName).ifPresent(first ->
                        prerequisites.save(ModulePrerequisite.of(module, first))));
    }
}
