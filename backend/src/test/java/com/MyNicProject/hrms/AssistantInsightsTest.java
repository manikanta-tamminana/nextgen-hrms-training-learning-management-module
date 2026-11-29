package com.MyNicProject.hrms;

import com.MyNicProject.hrms.ai.tool.HrmsToolbox;
import com.MyNicProject.hrms.ai.tool.ToolOutcome;
import com.MyNicProject.hrms.entity.Role;
import com.MyNicProject.hrms.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The assistant's answers about skills and assigned training, in basic mode. */
class AssistantInsightsTest extends SkillGapFixture {

    @Autowired
    private HrmsToolbox toolbox;

    @BeforeEach
    void mandatoryCourse() throws Exception {
        post_("/api/mandatory-training", officer, Map.of("moduleId", moduleId, "dueWithinDays", 30))
                .andExpect(status().isCreated());
    }

    @Test
    void answersAnEmployeesQuestionsAboutThemself() throws Exception {
        ask(employee, "What are my biggest skill gaps?")
                .andExpect(reply(containsString("45.5%")))
                .andExpect(reply(containsString("Financial Rules (essential)")))
                .andExpect(reply(containsString("Only 66.7% of required skills have been assessed")))
                .andExpect(jsonPath("$.toolsUsed[0]").value("get_skill_gaps"));
        ask(employee, "What skills are required for my job role?")
                .andExpect(reply(containsString("Accounts Officer")))
                .andExpect(reply(containsString("Financial Rules: level 4, essential (current level 2)")));
        ask(employee, "Which training modules should I complete next?")
                .andExpect(reply(containsString("Cyber Security Awareness: not started")))
                .andExpect(reply(containsString("mandatory")))
                .andExpect(reply(containsString("recommendations are not available yet")));
        ask(employee, "Why was this training recommended?")
                .andExpect(reply(containsString("no course has been recommended")))
                .andExpect(jsonPath("$.toolsUsed").isEmpty());
        ask(employee, "Is my mandatory training complete?")
                .andExpect(reply(containsString("1 of 1")));
        ask(employee, "What does the gap score mean?")
                .andExpect(reply(containsString("Skills and gap scores")));
    }

    @Test
    void answersAnOfficersQuestionsWithCalculatedFigures() throws Exception {
        // The officer is an employee too, so one of two people completes the mandatory course.
        completeCourse(employee, "A-1");

        ask(officer, "Which department has the largest training gap?")
                .andExpect(reply(containsString("Departments by average skill gap score")))
                .andExpect(reply(containsString("27.3%")));
        ask(officer, "Which skills require the most attention?")
                .andExpect(reply(containsString("Financial Rules: 6 gap points, 1 of 1 below")));
        ask(officer, "Which skill requirements have low assessment coverage?")
                .andExpect(reply(containsString("not assessed")));
        ask(officer, "What percentage of employees completed mandatory training?")
                .andExpect(reply(containsString("1 of 2 employees with mandatory training")))
                .andExpect(reply(containsString("(50%)")));
        ask(officer, "What percentage of employees completed the mandatory courses?")
                .andExpect(reply(containsString("(50%)")));
        ask(officer, "Which courses have low completion rates?")
                .andExpect(reply(containsString("by module, lowest first")));
        ask(officer, "Which training modules have low completion rates?")
                .andExpect(reply(containsString("Cyber Security Awareness: 1 of 2 completed (50%)")))
                .andExpect(jsonPath("$.toolsUsed[0]").value("get_training_compliance"));
        ask(officer, "What are the skill gaps of E-1?")
                .andExpect(reply(containsString("Skill gap score for employee E-1: 27.3%")));
        ask(officer, "What skills are required for an Accounts Officer?")
                .andExpect(reply(containsString("Accounts Officer: Financial Rules level 4")));
    }

    @Test
    void refusesOrganisationFiguresAndOtherPeopleToEmployees() throws Exception {
        for (String question : List.of("Which department has the largest training gap?",
                "Which skills require the most attention?",
                "What percentage of employees completed mandatory training?",
                "Which training modules have low completion rates?")) {
            ask(employee, question)
                    .andExpect(reply(containsString("not available to you")))
                    .andExpect(reply(not(containsString("%"))));
        }
        ask(employee, "What are the skill gaps of ADM-1?")
                .andExpect(reply(containsString("Employee not found")));
    }

    @Test
    void saysWhenItCannotAnswerInsteadOfListingSomethingElse() throws Exception {
        for (String question : List.of("Which instructor is the best?", "What is the average training cost?",
                "Compare the departments", "hello")) {
            ask(officer, question)
                    .andExpect(reply(containsString("can't answer that in basic mode")))
                    .andExpect(jsonPath("$.toolsUsed").isEmpty());
        }
        ask(employee, "Show my completed training")
                .andExpect(jsonPath("$.toolsUsed[0]").value("search_training_records"));
    }

    @Test
    void toolsKeepPermissionsAndSendNoNames() {
        var user = toolbox.sessionFor(new CurrentUser("E-1", "Name E-1", Role.USER));
        for (String tool : List.of("get_organisation_skill_gaps", "get_training_compliance",
                "list_skill_requirements")) {
            assertTrue(user.call(tool, Map.of()).isError(), tool);
        }
        for (String tool : List.of("get_skill_gaps", "get_training_plan")) {
            assertTrue(user.call(tool, Map.of("employee_id", "ADM-1")).isError(), tool);
            assertFalse(user.call(tool, Map.of()).isError(), tool);
        }

        var admin = toolbox.sessionFor(new CurrentUser("ADM-1", "Name ADM-1", Role.ADMIN));
        verifyNoNames(admin.call("get_skill_gaps", Map.of("employee_id", "E-1")));
        verifyNoNames(admin.call("get_training_plan", Map.of("employee_id", "E-1")));
        verifyNoNames(admin.call("get_organisation_skill_gaps", Map.of()));
        verifyNoNames(admin.call("get_training_compliance", Map.of()));
    }

    private void verifyNoNames(ToolOutcome outcome) {
        assertFalse(outcome.isError(), outcome.error());
        assertFalse(json.writeValueAsString(outcome.data()).contains("Name "));
    }

    private ResultActions ask(String token, String message) throws Exception {
        return post_("/api/assistant/chat", token, Map.of("message", message)).andExpect(status().isOk());
    }

    private static org.springframework.test.web.servlet.ResultMatcher reply(org.hamcrest.Matcher<String> matcher) {
        return jsonPath("$.reply").value(matcher);
    }
}
