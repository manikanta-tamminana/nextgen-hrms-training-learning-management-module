package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Recommendations through the API against a real database, without any model. */
class RecommendationTest extends PlanningFixture {

    @Test
    void ranksRealCoursesAndExplainsEachByRule() throws Exception {
        generate(employee, "E-1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.gapScore").value(45.5))
                .andExpect(jsonPath("$.formulaVersion").value("recommendation-v1"))
                .andExpect(jsonPath("$.current").value(true))
                .andExpect(jsonPath("$.outdated").value(false))
                .andExpect(jsonPath("$.gaps.length()").value(2))
                .andExpect(jsonPath("$.recommendations[*].module").value(contains(
                        "Cyber Security Awareness", "Financial Rules & Procedures", "Treasury Integration Systems")))
                .andExpect(jsonPath("$.recommendations[0].score").value(40.0))
                .andExpect(jsonPath("$.recommendations[0].readiness").value("READY"))
                .andExpect(jsonPath("$.recommendations[0].status").value("PROPOSED"))
                .andExpect(jsonPath("$.recommendations[0].explanation").value(containsString("Cyber Security")))
                .andExpect(jsonPath("$.recommendations[0].aiExplanation").isEmpty())
                .andExpect(jsonPath("$.recommendations[2].score").value(60.0))
                .andExpect(jsonPath("$.recommendations[2].readiness").value("NEEDS_PREREQUISITES"))
                .andExpect(jsonPath("$.recommendations[2].requiresFirst[0]").value("Financial Rules & Procedures"))
                // No AI service in this test: said plainly, and the rule text stands.
                .andExpect(jsonPath("$.ai.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.ai.source").value("RULES"))
                .andExpect(jsonPath("$.ai.text").isEmpty());
    }

    @Test
    void keepsHistoryAndSaysWhenItIsOutOfDate() throws Exception {
        long first = number(body(generate(employee, "E-1")), "$.id");
        completeCourse(employee, "R-1");

        get_("/api/employees/E-1/recommendation-runs/latest", employee)
                .andExpect(jsonPath("$.id").value(first))
                .andExpect(jsonPath("$.outdated").value(true))
                // The saved run still shows what was true when it was made.
                .andExpect(jsonPath("$.gapScore").value(45.5));

        generate(officer, "E-1").andExpect(jsonPath("$.gapScore").value(27.3))
                .andExpect(jsonPath("$.recommendations[*].module").value(not(hasItem("Cyber Security Awareness"))));
        get_("/api/employees/E-1/recommendation-runs", employee)
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].current").value(true))
                .andExpect(jsonPath("$.items[1].current").value(false));
        get_("/api/recommendation-runs/" + first, employee)
                .andExpect(jsonPath("$.current").value(false))
                .andExpect(jsonPath("$.recommendations.length()").value(3));
    }

    @Test
    void keepsEveryoneToTheirOwnData() throws Exception {
        String other = signedIn("E-2", Role.USER);
        long run = number(body(generate(employee, "E-1")), "$.id");

        generate(other, "E-1").andExpect(status().isNotFound());
        get_("/api/employees/E-1/recommendation-runs", other).andExpect(status().isNotFound());
        get_("/api/employees/E-1/recommendation-runs/latest", other).andExpect(status().isNotFound());
        get_("/api/recommendation-runs/" + run, other).andExpect(status().isNotFound());
        send("/api/recommendation-runs/" + run + "/explanations", other).andExpect(status().isNotFound());
        get_("/api/recommendations", employee).andExpect(status().isForbidden());
        post_("/api/recommendations/1/review", employee, decision("APPROVED", null, 0))
                .andExpect(status().isForbidden());
        get_("/api/employees/NOBODY/recommendation-runs", officer).andExpect(status().isNotFound());
        get_("/api/employees/E-2/recommendation-runs/latest", other).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(containsString("No recommendations")));
    }

    @Test
    void officersReviewAndMayAssignTheCourse() throws Exception {
        String run = body(generate(employee, "E-1"));
        long cyber = number(run, "$.recommendations[0].id");
        long rulesCourse = number(run, "$.recommendations[1].id");
        get_("/api/recommendations", officer).andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.items[0].employeeId").value("E-1"));

        review(officer, cyber, Map.of("decision", "APPROVED", "version", 0, "assign", true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations[0].status").value("APPROVED"))
                .andExpect(jsonPath("$.recommendations[0].reviewedByName").value("Name ADM-1"))
                .andExpect(jsonPath("$.recommendations[0].version").value(1));
        get_("/api/employees/E-1/training-plan", employee)
                .andExpect(jsonPath("$.items[0].module").value("Cyber Security Awareness"))
                .andExpect(jsonPath("$.items[0].assignedBy").value("Name ADM-1"));

        review(officer, cyber, decision("REJECTED", "No", 0)).andExpect(status().isConflict());
        review(officer, rulesCourse, decision("REJECTED", " ", 0)).andExpect(status().isBadRequest());
        review(officer, rulesCourse, decision("PROPOSED", null, 0)).andExpect(status().isBadRequest());
        review(officer, rulesCourse, Map.of("decision", "REJECTED", "note", "x", "version", 0, "assign", true))
                .andExpect(status().isBadRequest());
        review(officer, rulesCourse, decision("REJECTED", "Attended last year", 0)).andExpect(status().isOk());
        review(officer, 999_999L, decision("APPROVED", null, 0)).andExpect(status().isNotFound());

        // The employee no longer sees the rejected one; officers do.
        get_("/api/employees/E-1/recommendation-runs/latest", employee)
                .andExpect(jsonPath("$.recommendations.length()").value(2));
        get_("/api/employees/E-1/recommendation-runs/latest", officer)
                .andExpect(jsonPath("$.recommendations.length()").value(3));
        get_("/api/recommendations?status=REJECTED", officer).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/audit-events?employeeId=E-1&action=RECOMMENDATION_REVIEWED", officer)
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].details").value(containsString("Attended last year")));

        long replaced = number(run, "$.recommendations[2].id");
        generate(employee, "E-1");
        review(officer, replaced, decision("APPROVED", null, 0)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("newer set")));
    }

    @Test
    void officersCannotReviewThemselves() throws Exception {
        giveJobRole("ADM-1", accounts);
        long own = number(body(generate(officer, "ADM-1")), "$.recommendations[0].id");

        review(officer, own, decision("APPROVED", null, 0)).andExpect(status().isForbidden());
    }

    @Test
    void neverInventsACourseAndSaysWhenNoneFits() throws Exception {
        put_("/api/training-modules/" + moduleId + "/skills", officer, Map.of("skills", List.of()));

        generate(employee, "E-1")
                .andExpect(jsonPath("$.recommendations[*].module").value(not(hasItem("Cyber Security Awareness"))))
                .andExpect(jsonPath("$.summary").value(containsString(
                        "No suitable course available for: Cyber Security.")))
                .andExpect(jsonPath("$.gaps[1].bestCourseLevel").isEmpty());
        // Nothing is required of the officer, so nothing is suggested.
        generate(officer, "ADM-1").andExpect(jsonPath("$.recommendations.length()").value(0))
                .andExpect(jsonPath("$.summary").value(containsString("No skill requirements apply")))
                .andExpect(jsonPath("$.ai.status").value("NOT_REQUESTED"));
        send("/api/recommendation-runs/" + number(body(generate(officer, "ADM-1")), "$.id") + "/explanations",
                officer).andExpect(status().isConflict());
    }

    @Test
    void refusesAccountsThatAreNotActive() throws Exception {
        jdbc.update("update employee set account_status = 'PENDING' where employee_id = 'E-1'");

        generate(officer, "E-1").andExpect(status().isConflict());
    }

    @Test
    void keepsCoursesAndSkillsThatHistoryMentions() throws Exception {
        generate(employee, "E-1");
        jdbc.update("delete from module_prerequisite");
        jdbc.update("delete from module_skill");
        jdbc.update("delete from skill_requirement");
        jdbc.update("delete from employee_skill");

        delete_("/api/training-modules/" + treasury, officer).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Saved recommendations")));
        delete_("/api/skills/" + security, officer).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Saved recommendations")));
    }

    @Test
    void simultaneousRequestsLeaveExactlyOneCurrentRun() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> results = new ArrayList<>();
            for (String token : List.of(employee, officer, employee)) {
                results.add(pool.submit(() -> {
                    start.await();
                    return generate(token, "E-1").andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
            for (Future<Integer> result : results) {
                assertTrue(List.of(201, 409).contains(result.get()), "status " + result.get());
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from recommendation_run where superseded_at is null", Integer.class));
    }

    @Test
    void limitsHowOftenOnePersonMayGenerate() throws Exception {
        for (int i = 0; i < 10; i++) {
            generate(employee, "E-1").andExpect(status().isCreated());
        }
        generate(employee, "E-1").andExpect(status().isTooManyRequests());
    }

    @Test
    void sameDataGivesTheSameRecommendations() throws Exception {
        String first = body(generate(employee, "E-1"));
        String second = body(generate(employee, "E-1"));

        for (String path : List.of("$.recommendations[*].module", "$.recommendations[*].score",
                "$.recommendations[*].explanation", "$.summary")) {
            assertEquals(JsonPath.<Object>read(first, path).toString(),
                    JsonPath.<Object>read(second, path).toString(), path);
        }
    }

    private ResultActions generate(String token, String employeeId) throws Exception {
        return send("/api/employees/" + employeeId + "/recommendation-runs", token);
    }

    private ResultActions review(String token, long id, Object request) throws Exception {
        return post_("/api/recommendations/" + id + "/review", token, request);
    }
}
