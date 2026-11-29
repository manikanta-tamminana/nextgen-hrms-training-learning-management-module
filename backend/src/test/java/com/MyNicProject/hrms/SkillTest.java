package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Job roles, skills, requirements, ratings and what training adds to them. */
class SkillTest extends IntegrationTest {

    private String employee;
    private String officer;
    private long security;
    private long clerk;
    private Long department;

    @BeforeEach
    void catalog() throws Exception {
        officer = signedIn("ADM-1", Role.ADMIN);
        employee = signedIn("E-1", Role.USER);
        department = employees.findById("E-1").orElseThrow().getDepartment().getId();
        security = idOf(post_("/api/skills", officer, Map.of("name", "Cyber Security", "category", "Digital")));
        clerk = idOf(post_("/api/job-roles", officer, Map.of("name", "Records Clerk")));
        giveJobRole("E-1", clerk).andExpect(status().isOk())
                .andExpect(jsonPath("$.jobRole").value("Records Clerk"));
    }

    @Test
    void onlyOfficersManageSkillsAndRequirements() throws Exception {
        post_("/api/skills", employee, Map.of("name", "Mine")).andExpect(status().isForbidden());
        post_("/api/job-roles", employee, Map.of("name", "Mine")).andExpect(status().isForbidden());
        get_("/api/skill-requirements", employee).andExpect(status().isForbidden());
        post_("/api/skill-requirements", employee, requirement(null, clerk, 3, 2))
                .andExpect(status().isForbidden());
        put_("/api/training-modules/" + moduleId + "/skills", employee, moduleLevels(security, 3))
                .andExpect(status().isForbidden());
        get_("/api/skills", employee).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void requirementsAreValidated() throws Exception {
        post_("/api/skill-requirements", officer, requirement(null, null, 3, 2)).andExpect(status().isBadRequest());
        for (int level : new int[]{0, 6}) {
            post_("/api/skill-requirements", officer, requirement(null, clerk, level, 2))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.requiredLevel").exists());
        }
        post_("/api/skill-requirements", officer, requirement(null, clerk, 3, 4)).andExpect(status().isBadRequest());
        post_("/api/skill-requirements", officer, requirement(null, clerk, 3, 2)).andExpect(status().isCreated());
        post_("/api/skill-requirements", officer, requirement(null, clerk, 4, 1)).andExpect(status().isConflict());
        post_("/api/skills", officer, Map.of("name", "cyber security")).andExpect(status().isConflict());
    }

    @Test
    void overlappingRequirementsTakeTheHighestAndOthersDoNotApply() throws Exception {
        long other = idOf(post_("/api/job-roles", officer, Map.of("name", "Driver")));
        post_("/api/skill-requirements", officer, requirement(department, null, 4, 1)).andExpect(status().isCreated());
        post_("/api/skill-requirements", officer, requirement(null, clerk, 2, 3)).andExpect(status().isCreated());
        post_("/api/skill-requirements", officer, requirement(null, other, 5, 3)).andExpect(status().isCreated());
        post_("/api/skill-requirements", officer, requirement(department, other, 5, 3))
                .andExpect(status().isCreated());

        profile(employee, "E-1")
                .andExpect(jsonPath("$.skills.length()").value(1))
                .andExpect(jsonPath("$.skills[0].requiredLevel").value(4))
                .andExpect(jsonPath("$.skills[0].importance").value(3))
                .andExpect(jsonPath("$.skills[0].currentLevel").value(0));
    }

    @Test
    void selfRatingsAreShownButDoNotCount() throws Exception {
        rate(employee, "E-1", "self", 5).andExpect(status().isOk())
                .andExpect(jsonPath("$.skills[0].selfLevel").value(5))
                .andExpect(jsonPath("$.skills[0].currentLevel").value(0));
        rate(officer, "E-1", "verified", 2).andExpect(status().isOk())
                .andExpect(jsonPath("$.skills[0].verifiedLevel").value(2))
                .andExpect(jsonPath("$.skills[0].verifiedBy").value("Name ADM-1"))
                .andExpect(jsonPath("$.skills[0].currentLevel").value(2));
        // Changing the self-rating keeps the verified level.
        rate(employee, "E-1", "self", null).andExpect(jsonPath("$.skills[0].verifiedLevel").value(2));
        rate(officer, "E-1", "verified", null).andExpect(jsonPath("$.skills.length()").value(0));
    }

    @Test
    void peopleCannotVerifyThemselvesOrTouchOthers() throws Exception {
        String other = signedIn("E-2", Role.USER);
        rate(employee, "E-1", "verified", 5).andExpect(status().isForbidden());
        rate(officer, "ADM-1", "verified", 5).andExpect(status().isForbidden());
        rate(officer, "E-1", "self", 3).andExpect(status().isForbidden());
        rate(other, "E-1", "self", 3).andExpect(status().isNotFound());
        profile(other, "E-1").andExpect(status().isNotFound());
        profile(officer, "E-1").andExpect(status().isOk());
        rate(employee, "E-1", "self", 6).andExpect(status().isBadRequest());
    }

    @Test
    void onlyApprovedUnexpiredTrainingCounts() throws Exception {
        put_("/api/training-modules/" + moduleId + "/skills", officer, moduleLevels(security, 3))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].level").value(3));
        // Replacing the list with the same skill again must work.
        put_("/api/training-modules/" + moduleId + "/skills", officer, moduleLevels(security, 4))
                .andExpect(status().isOk());
        long record = createdId(createRecord(employee, recordData("COMPLETED", "SK-1"), pdf()));
        profile(employee, "E-1").andExpect(jsonPath("$.skills.length()").value(0));

        post_("/api/training-records/" + record + "/review", officer, decision(record, "APPROVED", null))
                .andExpect(status().isOk());
        profile(employee, "E-1")
                .andExpect(jsonPath("$.skills[0].trainingLevel").value(4))
                .andExpect(jsonPath("$.skills[0].currentLevel").value(4))
                .andExpect(jsonPath("$.skills[0].requiredLevel").isEmpty());
        // A higher verified level wins over training.
        rate(officer, "E-1", "verified", 5).andExpect(jsonPath("$.skills[0].currentLevel").value(5));
        rate(officer, "E-1", "verified", null);

        jdbc.update("update training_record set issue_date = current_date - 30, expiry_date = current_date - 5 "
                + "where record_id = ?", record);
        profile(employee, "E-1").andExpect(jsonPath("$.skills.length()").value(0));
    }

    @Test
    void inactiveSkillsStopCountingAndItemsInUseAreProtected() throws Exception {
        post_("/api/skill-requirements", officer, requirement(null, clerk, 3, 2)).andExpect(status().isCreated());
        delete_("/api/skills/" + security).andExpect(status().isConflict());
        delete_("/api/job-roles/" + clerk).andExpect(status().isConflict());

        put_("/api/skills/" + security, officer, Map.of("name", "Cyber Security", "active", false))
                .andExpect(status().isOk());
        profile(employee, "E-1").andExpect(jsonPath("$.skills.length()").value(0));
        rate(employee, "E-1", "self", 2).andExpect(status().isBadRequest());

        put_("/api/job-roles/" + clerk, officer, Map.of("name", "Records Clerk", "active", false));
        // Kept by someone who has it, refused for someone new.
        giveJobRole("E-1", clerk).andExpect(status().isOk());
        signedIn("E-2", Role.USER);
        giveJobRole("E-2", clerk).andExpect(status().isBadRequest());
        giveJobRole("E-1", null).andExpect(jsonPath("$.jobRole").isEmpty());
    }

    @Test
    void aDepartmentWithRequirementsCannotBeDeleted() throws Exception {
        String created = post_("/api/departments", officer, Map.of("name", "Temporary Unit"))
                .andReturn().getResponse().getContentAsString();
        long unit = ((Number) JsonPath.read(created, "$.id")).longValue();
        post_("/api/skill-requirements", officer, requirement(unit, null, 2, 2)).andExpect(status().isCreated());
        delete_("/api/departments/" + unit).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("requirements")));
        jdbc.update("delete from skill_requirement");
        delete_("/api/departments/" + unit).andExpect(status().isNoContent());
    }

    private Map<String, Object> requirement(Long departmentId, Long jobRoleId, int level, int importance) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("skillId", security);
        body.put("departmentId", departmentId);
        body.put("jobRoleId", jobRoleId);
        body.put("requiredLevel", level);
        body.put("importance", importance);
        return body;
    }

    private static Map<String, Object> moduleLevels(long skill, int level) {
        return Map.of("skills", List.of(Map.of("skillId", skill, "level", level)));
    }

    private ResultActions giveJobRole(String id, Long jobRole) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Name " + id);
        body.put("departmentId", department);
        body.put("jobRoleId", jobRole);
        return put_("/api/employees/" + id, officer, body);
    }

    private ResultActions profile(String token, String id) throws Exception {
        return get_("/api/employees/" + id + "/skills", token);
    }

    private ResultActions rate(String token, String id, String kind, Integer level) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("level", level);
        return put_("/api/employees/" + id + "/skills/" + security + "/" + kind, token, body);
    }

    private ResultActions put_(String url, String token, Object body) throws Exception {
        return mvc.perform(jsonRequest(put(url).header("Authorization", token), body));
    }

    private ResultActions delete_(String url) throws Exception {
        return mvc.perform(delete(url).header("Authorization", officer));
    }

    private static long idOf(ResultActions created) throws Exception {
        String body = created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
