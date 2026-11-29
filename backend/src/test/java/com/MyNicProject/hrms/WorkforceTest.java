package com.MyNicProject.hrms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Organisation figures and insights, without any model. */
class WorkforceTest extends PlanningFixture {

    @Test
    void calculatesTheWorkforceFigures() throws Exception {
        get_("/api/workforce/metrics", officer).andExpect(status().isOk())
                .andExpect(jsonPath("$.employeesByStatus.ACTIVE").value(2))
                .andExpect(jsonPath("$.skillTotals.averageScore").value(45.5))
                .andExpect(jsonPath("$.prioritySkills[0].skill").value("Financial Rules"))
                .andExpect(jsonPath("$.courseImpact[*].module").value(contains("Treasury Integration Systems",
                        "Cyber Security Awareness", "Financial Rules & Procedures")))
                .andExpect(jsonPath("$.courseImpact[0].gapPoints").value(6))
                .andExpect(jsonPath("$.skillDistribution[?(@.skill == 'Financial Rules')].atLevel[2]")
                        .value(contains(1)))
                .andExpect(jsonPath("$.skillsCoursesCannotClose.length()").value(0))
                .andExpect(jsonPath("$.trainingFollowUp.length()").value(0));

        jdbc.update("update training_module set active = false where module_id = ?", treasury);
        try {
            get_("/api/workforce/metrics", officer)
                    .andExpect(jsonPath("$.skillsCoursesCannotClose.length()").value(0));
            jdbc.update("delete from module_skill where module_id = ?", moduleId);
            get_("/api/workforce/metrics", officer)
                    .andExpect(jsonPath("$.skillsCoursesCannotClose[0].skill").value("Cyber Security"))
                    .andExpect(jsonPath("$.skillsCoursesCannotClose[0].bestCourseLevel").isEmpty());
        } finally {
            jdbc.update("update training_module set active = true where module_id = ?", treasury);
        }
    }

    @Test
    void comparesCertificatesWithLaterVerification() throws Exception {
        completeCourse(employee, "FU-1");
        get_("/api/workforce/metrics", officer)
                .andExpect(jsonPath("$.trainingFollowUp[0].approvedCompletions").value(1))
                .andExpect(jsonPath("$.trainingFollowUp[0].verifiedAfterwards").value(0));

        verify("E-1", security, 3);

        get_("/api/workforce/metrics", officer)
                .andExpect(jsonPath("$.trainingFollowUp[0].verifiedAfterwards").value(1))
                .andExpect(jsonPath("$.trainingFollowUp[0].confirmedAtTaughtLevel").value(1));
    }

    @Test
    void listsWhoNeedsASkill() throws Exception {
        get_("/api/skills/" + rules + "/gaps", officer).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].employeeId").value("E-1"))
                .andExpect(jsonPath("$.items[0].gap").value(2));
        get_("/api/skills/" + procurement + "/gaps", officer).andExpect(jsonPath("$.totalElements").value(0));
        get_("/api/skills/" + procurement + "/gaps?includeMet=true&page=1&size=1", officer)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items.length()").value(0));
        get_("/api/skills/999999/gaps", officer).andExpect(status().isNotFound());
    }

    @Test
    void savesInsightsWhoseFiguresComeFromTheFacts() throws Exception {
        post_("/api/mandatory-training", officer, Map.of("moduleId", moduleId, "dueWithinDays", 30))
                .andExpect(status().isCreated());

        String created = body(send("/api/workforce/insights", officer).andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.facts[?(@.id == 'org.skills')].statement").value(contains(containsString("45.5%"))))
                .andExpect(jsonPath("$.facts[?(@.id == 'training.mandatory')].statement")
                        .value(contains(containsString("0 of 2 employees"))))
                .andExpect(jsonPath("$.findings[*].source").value(everyItem(is("RULES")))));

        List<String> ids = JsonPath.read(created, "$.facts[*].id");
        List<List<String>> cited = JsonPath.read(created, "$.findings[*].factIds");
        assertFalse(cited.isEmpty());
        cited.forEach(list -> assertTrue(ids.containsAll(list), list.toString()));
        // Facts carry no names or employee IDs.
        assertFalse(JsonPath.<List<String>>read(created, "$.facts[*].statement").toString().matches(".*(Name |E-1).*"));

        long id = number(created, "$.id");
        get_("/api/workforce/insights", officer).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/workforce/insights/" + id, officer).andExpect(jsonPath("$.facts.length()").value(ids.size()));
        get_("/api/workforce/insights/999999", officer).andExpect(status().isNotFound());
    }

    @Test
    void isForReportingOfficersOnly() throws Exception {
        for (String url : List.of("/api/workforce/metrics", "/api/skills/" + rules + "/gaps",
                "/api/workforce/insights", "/api/workforce/insights/1", "/api/ai/usage")) {
            get_(url, employee).andExpect(status().isForbidden());
        }
        send("/api/workforce/insights", employee).andExpect(status().isForbidden());
        send("/api/workforce/insights/1/interpretation", employee).andExpect(status().isForbidden());
    }
}
