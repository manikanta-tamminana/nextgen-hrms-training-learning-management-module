package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Learning roadmaps through the API. */
class RoadmapTest extends PlanningFixture {

    @Test
    void ordersRealCoursesWithMilestonesAndAProjection() throws Exception {
        generate(employee, "E-1").andExpect(status().isCreated())
                .andExpect(jsonPath("$.startScore").value(45.5))
                .andExpect(jsonPath("$.projectedScore").value(0.0))
                .andExpect(jsonPath("$.steps[*].module").value(contains(
                        "Cyber Security Awareness", "Financial Rules & Procedures", "Treasury Integration Systems")))
                .andExpect(jsonPath("$.steps[0].scoreAfter").value(27.3))
                .andExpect(jsonPath("$.steps[0].milestone").value(containsString("Cyber Security at level 2")))
                .andExpect(jsonPath("$.steps[0].progress").value("NONE"))
                .andExpect(jsonPath("$.steps[2].requiresFirst[0]").value("Financial Rules & Procedures"))
                .andExpect(jsonPath("$.targets.length()").value(3))
                .andExpect(jsonPath("$.completedSteps").value(0))
                .andExpect(jsonPath("$.status").value("PROPOSED"))
                .andExpect(jsonPath("$.ai.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.steps[0].guidance").isEmpty());
    }

    @Test
    void readsProgressFromRecordsAndNeverClaimsItEarly() throws Exception {
        generate(employee, "E-1");
        long record = createdId(createRecord(employee, recordData("COMPLETED", "RM-1"), pdf()));
        latest(employee).andExpect(jsonPath("$.steps[0].progress").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.completedSteps").value(0))
                .andExpect(jsonPath("$.currentScore").value(45.5));

        post_("/api/training-records/" + record + "/review", officer, decision(record, "APPROVED", null))
                .andExpect(status().isOk());

        latest(employee).andExpect(jsonPath("$.steps[0].progress").value("COMPLETED"))
                .andExpect(jsonPath("$.completedSteps").value(1))
                .andExpect(jsonPath("$.currentScore").value(27.3))
                .andExpect(jsonPath("$.targets[?(@.skill == 'Cyber Security')].startLevel").value(contains(0)))
                .andExpect(jsonPath("$.targets[?(@.skill == 'Cyber Security')].currentLevel").value(contains(3)));
    }

    @Test
    void officersReviewAndRejectedPlansLeaveTheEmployeesView() throws Exception {
        long id = number(body(generate(employee, "E-1")), "$.id");
        get_("/api/roadmaps", officer).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/roadmaps", employee).andExpect(status().isForbidden());
        post_("/api/roadmaps/" + id + "/review", employee, decision("APPROVED", null, 0))
                .andExpect(status().isForbidden());
        post_("/api/roadmaps/" + id + "/review", officer, decision("REJECTED", null, 0))
                .andExpect(status().isBadRequest());
        post_("/api/roadmaps/" + id + "/review", officer, decision("APPROVED", null, 7))
                .andExpect(status().isConflict());
        post_("/api/roadmaps/" + id + "/review", officer, decision("REJECTED", "Order differently", 0))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewNote").value("Order differently"));

        latest(employee).andExpect(status().isNotFound());
        get_("/api/roadmaps/" + id, employee).andExpect(status().isNotFound());
        get_("/api/employees/E-1/roadmaps", employee).andExpect(jsonPath("$.totalElements").value(0));
        get_("/api/employees/E-1/roadmaps", officer).andExpect(jsonPath("$.totalElements").value(1));

        generate(employee, "E-1").andExpect(jsonPath("$.status").value("PROPOSED"));
        post_("/api/roadmaps/" + id + "/review", officer, decision("APPROVED", null, 2))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value(containsString("newer")));
    }

    @Test
    void keepsPlansPrivate() throws Exception {
        String other = signedIn("E-2", Role.USER);
        long id = number(body(generate(employee, "E-1")), "$.id");

        generate(other, "E-1").andExpect(status().isNotFound());
        get_("/api/roadmaps/" + id, other).andExpect(status().isNotFound());
        get_("/api/employees/E-1/roadmaps/latest", other).andExpect(status().isNotFound());
        send("/api/roadmaps/" + id + "/guidance", other).andExpect(status().isNotFound());
    }

    private ResultActions generate(String token, String employeeId) throws Exception {
        return send("/api/employees/" + employeeId + "/roadmaps", token);
    }

    private ResultActions latest(String token) throws Exception {
        return get_("/api/employees/E-1/roadmaps/latest", token);
    }
}
