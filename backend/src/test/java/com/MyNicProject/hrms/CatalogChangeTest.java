package com.MyNicProject.hrms;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Changing and removing catalog entries, rules and requirements, and re-reading one roadmap. */
class CatalogChangeTest extends PlanningFixture {

    @Test
    void anOfficerRenamesAndRetiresCatalogEntries() throws Exception {
        long type = idOf(post_("/api/training-types", officer, Map.of("name", "Workshop A")));
        put_("/api/training-types/" + type, officer, Map.of("name", "Workshop B", "active", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Workshop B"));
        get_("/api/training-types", officer).andExpect(jsonPath("$[*].name").value(hasItem("Workshop B")));

        long department = idOf(post_("/api/departments", officer, Map.of("name", "Unit A")));
        put_("/api/departments/" + department, officer, Map.of("name", "Unit B"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Unit B"));
        get_("/api/departments", officer).andExpect(jsonPath("$[*].name").value(hasItem("Unit B")))
                .andExpect(jsonPath("$[*].name").value(not(hasItem("Unit A"))));

        long activeType = idOf(post_("/api/training-types", officer, Map.of("name", "Clinic")));
        long module = idOf(post_("/api/training-modules", officer, Map.of("name", "Course A", "typeId", activeType)));
        put_("/api/training-modules/" + module, officer,
                Map.of("name", "Course B", "typeId", activeType, "active", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Course B"))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void unusedEntriesCanBeDeletedAndUsedOnesCannot() throws Exception {
        long spare = idOf(post_("/api/instructors", officer, Map.of("name", "Spare Trainer")));
        delete_("/api/instructors/" + spare, officer).andExpect(status().isNoContent());
        get_("/api/instructors", officer).andExpect(jsonPath("$[*].name").value(not(hasItem("Spare Trainer"))));
        createdId(createRecord(employee, recordData("IN_PROGRESS", null), null));
        delete_("/api/instructors/" + instructorId, officer).andExpect(status().isConflict());

        long role = idOf(post_("/api/job-roles", officer, Map.of("name", "Spare Role")));
        delete_("/api/job-roles/" + role, officer).andExpect(status().isNoContent());
        delete_("/api/job-roles/" + accounts, officer).andExpect(status().isConflict());

        long skill = skill("Spare Skill");
        delete_("/api/skills/" + skill, officer).andExpect(status().isNoContent());
        delete_("/api/skills/" + rules, officer).andExpect(status().isConflict());
        get_("/api/skills", officer).andExpect(jsonPath("$[*].name").value(not(hasItem("Spare Skill"))));
    }

    @Test
    void changingASkillRequirementChangesTheScore() throws Exception {
        get_("/api/employees/E-1/skill-gaps", employee).andExpect(jsonPath("$.summary.score").value(45.5));
        long extra = skill("Record Keeping");
        long requirement = idOf(post_("/api/skill-requirements", officer,
                Map.of("skillId", extra, "jobRoleId", accounts, "requiredLevel", 2, "importance", 1)));
        // 12 of 24 points are missing with the new requirement.
        get_("/api/employees/E-1/skill-gaps", employee).andExpect(jsonPath("$.summary.score").value(50.0));

        put_("/api/skill-requirements/" + requirement, officer,
                Map.of("skillId", extra, "jobRoleId", accounts, "requiredLevel", 4, "importance", 2))
                .andExpect(status().isOk()).andExpect(jsonPath("$.requiredLevel").value(4));
        get_("/api/employees/E-1/skill-gaps", employee).andExpect(jsonPath("$.summary.maximumPoints").value(30));

        delete_("/api/skill-requirements/" + requirement, officer).andExpect(status().isNoContent());
        get_("/api/employees/E-1/skill-gaps", employee).andExpect(jsonPath("$.summary.score").value(45.5));
        get_("/api/training-modules/" + moduleId + "/skills", employee)
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].skill").value("Cyber Security"))
                .andExpect(jsonPath("$[0].level").value(3));
    }

    @Test
    void changingATrainingRuleChangesThePlan() throws Exception {
        long rule = idOf(post_("/api/mandatory-training", officer, Map.of("moduleId", moduleId, "dueWithinDays", 30)));
        plan().andExpect(jsonPath("$.items.length()").value(1));

        put_("/api/mandatory-training/" + rule, officer,
                Map.of("moduleId", moduleId, "dueWithinDays", 60, "active", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dueWithinDays").value(60))
                .andExpect(jsonPath("$.active").value(false));
        plan().andExpect(jsonPath("$.items.length()").value(0));

        delete_("/api/mandatory-training/" + rule, officer).andExpect(status().isNoContent());
        get_("/api/mandatory-training", officer).andExpect(jsonPath("$.length()").value(0));
        get_("/api/audit-events?action=TRAINING_RULE_DELETED", officer)
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void oneRoadmapCanBeReadAgainAndAskedForGuidance() throws Exception {
        String created = body(mvc.perform(post("/api/employees/E-1/roadmaps").header("Authorization", employee))
                .andExpect(status().isCreated()));
        long id = number(created, "$.id");

        get_("/api/roadmaps/" + id, employee).andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value("E-1"))
                .andExpect(jsonPath("$.steps.length()").value(3));
        // No model is configured here: the plan stays complete and says why there is no text.
        send("/api/roadmaps/" + id + "/guidance", employee).andExpect(status().isOk())
                .andExpect(jsonPath("$.ai.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.ai.note").isNotEmpty())
                .andExpect(jsonPath("$.steps.length()").value(3));
    }

    private ResultActions plan() throws Exception {
        return get_("/api/employees/E-1/training-plan", employee);
    }
}
