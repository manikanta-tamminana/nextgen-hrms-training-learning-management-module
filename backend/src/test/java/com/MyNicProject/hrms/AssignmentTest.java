package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Role;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Mandatory training, enrollments, plans and completion figures. */
class AssignmentTest extends IntegrationTest {

    private String officer;
    private String employee;

    @BeforeEach
    void people() throws Exception {
        officer = signedIn("ADM-1", Role.ADMIN);
        employee = signedIn("E-1", Role.USER);
    }

    @Test
    void onlyOfficersManageRulesAndSeeCompliance() throws Exception {
        get_("/api/mandatory-training", employee).andExpect(status().isForbidden());
        post_("/api/mandatory-training", employee, rule(null, null, 30)).andExpect(status().isForbidden());
        get_("/api/training-compliance", employee).andExpect(status().isForbidden());
    }

    @Test
    void rulesAreValidated() throws Exception {
        post_("/api/mandatory-training", officer, rule(null, null, 0)).andExpect(status().isBadRequest());
        post_("/api/mandatory-training", officer, rule(null, null, 366)).andExpect(status().isBadRequest());
        post_("/api/mandatory-training", officer, rule(999_999L, null, 30)).andExpect(status().isBadRequest());
        post_("/api/mandatory-training", officer, rule(null, null, 30)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.startDate").value(LocalDate.now(clock).toString()));
        post_("/api/mandatory-training", officer, rule(null, null, 10)).andExpect(status().isConflict());
    }

    @Test
    void newPeopleMatchingARuleAppearAutomatically() throws Exception {
        post_("/api/mandatory-training", officer, rule(null, null, 30)).andExpect(status().isCreated());
        String newcomer = signedIn("E-NEW", Role.USER);
        employee("E-NOLOGIN", Role.USER, AccountStatus.NO_ACCOUNT);
        employee("E-GONE", Role.USER, AccountStatus.DISABLED);

        plan(newcomer, "E-NEW").andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].mandatory").value(true))
                .andExpect(jsonPath("$.items[0].status").value("NOT_STARTED"))
                .andExpect(jsonPath("$.items[0].dueDate").value(LocalDate.now(clock).plusDays(30).toString()));
        plan(officer, "E-GONE").andExpect(jsonPath("$.items.length()").value(0));
        // ADM-1, E-1, E-NEW and E-NOLOGIN count; the disabled account does not.
        get_("/api/training-compliance", officer).andExpect(jsonPath("$.mandatoryAssignments").value(4))
                .andExpect(jsonPath("$.employeesWithMandatory").value(4))
                .andExpect(jsonPath("$.employeesCompliant").value(0));
    }

    @Test
    void completionFollowsTheCertificate() throws Exception {
        post_("/api/mandatory-training", officer, rule(null, null, 30));
        long record = createdId(createRecord(employee, recordData("COMPLETED", "MAN-1"), pdf()));
        plan(employee, "E-1").andExpect(jsonPath("$.items[0].status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.items[0].recordId").value(record));
        post_("/api/training-records/" + record + "/review", officer, decision(record, "APPROVED", null));
        plan(employee, "E-1").andExpect(jsonPath("$.items[0].status").value("COMPLETED"));
        get_("/api/training-compliance", officer)
                .andExpect(jsonPath("$.mandatoryCompleted").value(1))
                .andExpect(jsonPath("$.employeesCompliant").value(1))
                .andExpect(jsonPath("$.byModule[0].assigned").value(2))
                .andExpect(jsonPath("$.byModule[0].completed").value(1));

        // Age the rule and the account so the period has passed, then let the certificate lapse.
        jdbc.update("update mandatory_training set start_date = current_date - 90");
        jdbc.update("update employee set created_at = current_timestamp - interval '90 days'");
        jdbc.update("update training_record set issue_date = current_date - 60, expiry_date = current_date - 3");
        plan(employee, "E-1").andExpect(jsonPath("$.items[0].status").value("OVERDUE"))
                .andExpect(jsonPath("$.items[0].expiredOn").exists());
        get_("/api/training-compliance", officer).andExpect(jsonPath("$.overdue").value(2))
                .andExpect(jsonPath("$.overdueList.length()").value(2));
    }

    @Test
    void employeesEnrollAndCancelOnlyForThemselves() throws Exception {
        String other = signedIn("E-2", Role.USER);
        enroll(employee, "E-2", null).andExpect(status().isForbidden());
        get_("/api/employees/E-2/training-plan", employee).andExpect(status().isNotFound());

        long own = enrollmentId(enroll(employee, null, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeId").value("E-1"))
                .andExpect(jsonPath("$.items[0].selfChosen").value(true)));
        enroll(employee, null, null).andExpect(status().isConflict());
        delete_("/api/enrollments/" + own, other).andExpect(status().isNotFound());
        delete_("/api/enrollments/" + own, employee).andExpect(status().isNoContent());

        long assigned = enrollmentId(enroll(officer, "E-1", LocalDate.now(clock).plusDays(7))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.items[0].selfChosen").value(false))
                .andExpect(jsonPath("$.items[0].assignedBy").value("Name ADM-1")));
        delete_("/api/enrollments/" + assigned, employee).andExpect(status().isForbidden());
        delete_("/api/enrollments/" + assigned, officer).andExpect(status().isNoContent());
    }

    @Test
    void enrollmentRulesAreEnforced() throws Exception {
        enroll(officer, "E-1", LocalDate.now(clock).minusDays(1)).andExpect(status().isBadRequest());
        enroll(officer, "nobody", null).andExpect(status().isNotFound());
        employee("E-WAIT", Role.USER, AccountStatus.PENDING);
        enroll(officer, "E-WAIT", null).andExpect(status().isConflict());

        long record = createdId(createRecord(employee, recordData("COMPLETED", "HAVE-1"), pdf()));
        post_("/api/training-records/" + record + "/review", officer, decision(record, "APPROVED", null));
        enroll(employee, null, null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("valid certificate")));
    }

    @Test
    void itemsUsedByRulesAndEnrollmentsAreProtected() throws Exception {
        long role = idOf(post_("/api/job-roles", officer, Map.of("name", "Guard")));
        post_("/api/mandatory-training", officer, rule(null, role, 30)).andExpect(status().isCreated());
        delete_("/api/job-roles/" + role, officer).andExpect(status().isConflict());
        delete_("/api/training-modules/" + moduleId, officer).andExpect(status().isConflict());
        jdbc.update("delete from mandatory_training");
        enroll(employee, null, null);
        delete_("/api/training-modules/" + moduleId, officer).andExpect(status().isConflict());
    }

    private Map<String, Object> rule(Long departmentId, Long jobRoleId, int days) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("moduleId", moduleId);
        body.put("departmentId", departmentId);
        body.put("jobRoleId", jobRoleId);
        body.put("dueWithinDays", days);
        return body;
    }

    private ResultActions enroll(String token, String employeeId, LocalDate due) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", employeeId);
        body.put("moduleId", moduleId);
        body.put("dueDate", due == null ? null : due.toString());
        return post_("/api/enrollments", token, body);
    }

    private ResultActions plan(String token, String employeeId) throws Exception {
        return get_("/api/employees/" + employeeId + "/training-plan", token).andExpect(status().isOk());
    }

    private ResultActions delete_(String url, String token) throws Exception {
        return mvc.perform(delete(url).header("Authorization", token));
    }

    private static long enrollmentId(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.items[0].enrollmentId")).longValue();
    }

    private static long idOf(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
