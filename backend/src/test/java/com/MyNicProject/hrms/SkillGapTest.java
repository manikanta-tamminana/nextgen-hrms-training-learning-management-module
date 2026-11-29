package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Role;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Skill gaps through the API against a real database. */
class SkillGapTest extends SkillGapFixture {

    @Test
    void reportsOnePersonsScoreWithItsWorking() throws Exception {
        gaps(employee, "E-1").andExpect(status().isOk())
                .andExpect(jsonPath("$.jobRole").value("Accounts Officer"))
                .andExpect(jsonPath("$.summary.score").value(45.5))
                .andExpect(jsonPath("$.summary.gapPoints").value(10))
                .andExpect(jsonPath("$.summary.maximumPoints").value(22))
                .andExpect(jsonPath("$.summary.coverage").value(66.7))
                .andExpect(jsonPath("$.skills.length()").value(3))
                .andExpect(jsonPath("$.skills[0].skill").value("Financial Rules"))
                .andExpect(jsonPath("$.skills[0].gap").value(2))
                .andExpect(jsonPath("$.skills[0].evidence").value("VERIFIED"))
                .andExpect(jsonPath("$.skills[1].evidence").value("UNASSESSED"));
        gaps(officer, "ADM-1").andExpect(jsonPath("$.summary.score").isEmpty())
                .andExpect(jsonPath("$.skills.length()").value(0));
    }

    @Test
    void onlyVerificationAndApprovedUnexpiredTrainingCloseAGap() throws Exception {
        rate(employee, "E-1", security, "self", 5);
        gaps(employee, "E-1").andExpect(jsonPath("$.summary.score").value(45.5))
                .andExpect(jsonPath("$.skills[1].evidence").value("SELF_ONLY"));

        long record = createdId(createRecord(employee, recordData("COMPLETED", "GAP-1"), pdf()));
        gaps(employee, "E-1").andExpect(jsonPath("$.summary.score").value(45.5));

        post_("/api/training-records/" + record + "/review", officer, decision(record, "APPROVED", null))
                .andExpect(status().isOk());
        // Cyber security closes: 6 of 22 points remain. The two closed skills then sort by name.
        gaps(employee, "E-1").andExpect(jsonPath("$.summary.score").value(27.3))
                .andExpect(jsonPath("$.summary.coverage").value(100.0))
                .andExpect(jsonPath("$.skills[1].skill").value("Cyber Security"))
                .andExpect(jsonPath("$.skills[1].evidence").value("TRAINING"))
                .andExpect(jsonPath("$.skills[1].trainingModule").value("Cyber Security Awareness"));
        organisation("").andExpect(jsonPath("$.totals.averageScore").value(27.3));

        LocalDate today = LocalDate.now(clock);
        jdbc.update("update training_record set issue_date = ?, expiry_date = ? where record_id = ?",
                today.minusDays(30), today.minusDays(1), record);
        gaps(employee, "E-1").andExpect(jsonPath("$.summary.score").value(45.5));
        organisation("").andExpect(jsonPath("$.totals.averageScore").value(45.5));
    }

    @Test
    void protectsOtherPeopleAndOrganisationFigures() throws Exception {
        String other = signedIn("E-2", Role.USER);
        gaps(other, "E-1").andExpect(status().isNotFound());
        gaps(officer, "E-1").andExpect(status().isOk());
        gaps(officer, "NOBODY").andExpect(status().isNotFound());
        get_("/api/skill-gaps", employee).andExpect(status().isForbidden());
        mvc.perform(get("/api/skill-gaps")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/employees/E-1/skill-gaps")).andExpect(status().isUnauthorized());
    }

    @Test
    void ranksDepartmentsSkillsAndPeopleAndAppliesFilters() throws Exception {
        Long second = departments.findAllByOrderByNameAsc().get(1).getId();
        // In the directory without a login: counted. Waiting or disabled: not counted.
        add("E-3", AccountStatus.NO_ACCOUNT, second);
        add("E-4", AccountStatus.PENDING, second);
        add("E-5", AccountStatus.DISABLED, second);

        organisation("")
                .andExpect(jsonPath("$.totals.employees").value(3))
                .andExpect(jsonPath("$.totals.employeesScored").value(2))
                .andExpect(jsonPath("$.totals.employeesWithoutRequirements").value(1))
                // The mean of 45.45% and 100%.
                .andExpect(jsonPath("$.totals.averageScore").value(72.7))
                .andExpect(jsonPath("$.totals.coverage").value(33.3))
                .andExpect(jsonPath("$.departments[0].departmentId").value(second))
                .andExpect(jsonPath("$.departments[0].averageScore").value(100.0))
                .andExpect(jsonPath("$.departments[1].averageScore").value(45.5))
                .andExpect(jsonPath("$.skills[0].skill").value("Financial Rules"))
                .andExpect(jsonPath("$.skills[0].gapPoints").value(18))
                .andExpect(jsonPath("$.skills[0].employeesBelow").value(2))
                .andExpect(jsonPath("$.skills[1].skill").value("Cyber Security"))
                .andExpect(jsonPath("$.skills[1].gapPoints").value(8))
                .andExpect(jsonPath("$.skills[1].employeesUnassessed").value(2))
                .andExpect(jsonPath("$.skills[2].gapPoints").value(6))
                .andExpect(jsonPath("$.employees[0].employeeId").value("E-3"))
                .andExpect(jsonPath("$.employees.length()").value(2));

        organisation("?departmentId=" + department)
                .andExpect(jsonPath("$.totals.employees").value(2))
                .andExpect(jsonPath("$.totals.averageScore").value(45.5));
        organisation("?jobRoleId=" + accounts + "&departmentId=" + second)
                .andExpect(jsonPath("$.totals.employees").value(1))
                .andExpect(jsonPath("$.totals.averageScore").value(100.0));
        organisation("?departmentId=999999")
                .andExpect(jsonPath("$.totals.employees").value(0))
                .andExpect(jsonPath("$.totals.averageScore").isEmpty());
    }

    @Test
    void organisationFiguresAgreeWithEachPersonAndWithPlainSql() throws Exception {
        Long second = departments.findAllByOrderByNameAsc().get(1).getId();
        add("E-3", AccountStatus.NO_ACCOUNT, second);
        add("E-4", AccountStatus.PENDING, second);
        // Overlapping, department-only, combined and inactive requirements.
        require(procurement, department, null, 4, 1);
        require(rules, second, accounts, 5, 1);
        long drafting = skill("Drafting");
        require(drafting, second, null, 2, 3);
        long retired = skill("Retired");
        require(retired, null, accounts, 5, 3);
        jdbc.update("update skill set active = false where skill_id = ?", retired);
        completeCourse(employee, "SQL-1");

        String body = organisation("").andReturn().getResponse().getContentAsString();

        List<Map<String, Object>> people = JsonPath.read(body, "$.employees");
        // E-1 and E-3, and the officer, who shares E-1's department and so its requirement.
        assertEquals(3, people.size());
        for (Map<String, Object> person : people) {
            String own = gaps(officer, (String) person.get("employeeId"))
                    .andReturn().getResponse().getContentAsString();
            assertEquals(JsonPath.<Object>read(own, "$.summary.score"), person.get("score"));
            assertEquals(JsonPath.<Object>read(own, "$.summary.gapPoints"), person.get("gapPoints"));
        }

        // The same rule written independently of the application code.
        Map<String, Object> sql = jdbc.queryForMap("""
                with required as (
                    select e.employee_id, r.skill_id, max(r.required_level) as level, max(r.importance) as weight
                    from employee e
                    join skill_requirement r
                      on (r.department_id is null or r.department_id = e.department_id)
                     and (r.job_role_id is null or r.job_role_id = e.job_role_id)
                    join skill s on s.skill_id = r.skill_id and s.active
                    where e.account_status in ('ACTIVE', 'NO_ACCOUNT')
                    group by e.employee_id, r.skill_id),
                held as (
                    select q.level, q.weight, greatest(
                        coalesce((select v.verified_level from employee_skill v
                                  where v.employee_id = q.employee_id and v.skill_id = q.skill_id), 0),
                        coalesce((select max(m.level_taught) from training_record t
                                  join module_skill m on m.module_id = t.module_id
                                  where t.employee_id = q.employee_id and m.skill_id = q.skill_id
                                    and t.status = 'COMPLETED' and t.approval_status = 'APPROVED'
                                    and (t.expiry_date is null or t.expiry_date >= ?)), 0)) as current
                    from required q)
                select sum(greatest(level - current, 0) * weight) as missing,
                       sum(level * weight) as maximum from held
                """, LocalDate.now(clock));
        List<Integer> missing = JsonPath.read(body, "$.skills[*].gapPoints");
        assertEquals(((Number) sql.get("missing")).intValue(), missing.stream().mapToInt(Integer::intValue).sum());
        int maximum = 0;
        for (Map<String, Object> person : people) {
            String own = gaps(officer, (String) person.get("employeeId"))
                    .andReturn().getResponse().getContentAsString();
            maximum += JsonPath.<Integer>read(own, "$.summary.maximumPoints");
        }
        assertEquals(((Number) sql.get("maximum")).intValue(), maximum);
    }

    private void add(String id, AccountStatus status, Long departmentId) {
        employee(id, Role.USER, status);
        jdbc.update("update employee set department_id = ?, job_role_id = ? where employee_id = ?",
                departmentId, accounts, id);
    }

    private org.springframework.test.web.servlet.ResultActions gaps(String token, String id) throws Exception {
        return get_("/api/employees/" + id + "/skill-gaps", token);
    }

    private org.springframework.test.web.servlet.ResultActions organisation(String query) throws Exception {
        return get_("/api/skill-gaps" + query, officer).andExpect(status().isOk());
    }
}
