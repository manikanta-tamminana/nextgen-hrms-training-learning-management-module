package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The worked example from the documentation: an accounts officer who needs three
 * skills, with two verified, scores 10 of 22 weighted points (45.5%).
 */
abstract class SkillGapFixture extends IntegrationTest {

    protected String officer;
    protected String employee;
    protected Long department;
    protected long accounts;
    protected long rules;
    protected long procurement;
    protected long security;

    @BeforeEach
    void accountsOfficer() throws Exception {
        officer = signedIn("ADM-1", Role.ADMIN);
        employee = signedIn("E-1", Role.USER);
        department = employees.findById("E-1").orElseThrow().getDepartment().getId();
        rules = skill("Financial Rules");
        procurement = skill("Public Procurement");
        security = skill("Cyber Security");
        accounts = idOf(post_("/api/job-roles", officer, Map.of("name", "Accounts Officer")));
        require(rules, null, accounts, 4, 3);
        require(procurement, null, accounts, 3, 2);
        require(security, null, accounts, 2, 2);
        giveJobRole("E-1", accounts);
        verify("E-1", rules, 2);
        verify("E-1", procurement, 3);
        // The course used by the record tests teaches the third skill.
        mvc.perform(jsonRequest(put("/api/training-modules/" + moduleId + "/skills").header("Authorization", officer),
                Map.of("skills", List.of(Map.of("skillId", security, "level", 3))))).andExpect(status().isOk());
    }

    protected long skill(String name) throws Exception {
        return idOf(post_("/api/skills", officer, Map.of("name", name)));
    }

    protected void require(long skill, Long departmentId, Long jobRoleId, int level, int importance)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("skillId", skill);
        body.put("departmentId", departmentId);
        body.put("jobRoleId", jobRoleId);
        body.put("requiredLevel", level);
        body.put("importance", importance);
        post_("/api/skill-requirements", officer, body).andExpect(status().isCreated());
    }

    protected void giveJobRole(String id, Long jobRole) {
        jdbc.update("update employee set job_role_id = ? where employee_id = ?", jobRole, id);
    }

    protected void verify(String id, long skill, int level) throws Exception {
        rate(officer, id, skill, "verified", level);
    }

    protected ResultActions rate(String token, String id, long skill, String kind, Integer level) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("level", level);
        return mvc.perform(jsonRequest(
                put("/api/employees/" + id + "/skills/" + skill + "/" + kind).header("Authorization", token), body))
                .andExpect(status().isOk());
    }

    /** Submits and approves a certificate for the fixture's course. */
    protected long completeCourse(String token, String certificate) throws Exception {
        long record = createdId(createRecord(token, recordData("COMPLETED", certificate), pdf()));
        post_("/api/training-records/" + record + "/review", officer, decision(record, "APPROVED", null))
                .andExpect(status().isOk());
        return record;
    }

    protected static long idOf(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
