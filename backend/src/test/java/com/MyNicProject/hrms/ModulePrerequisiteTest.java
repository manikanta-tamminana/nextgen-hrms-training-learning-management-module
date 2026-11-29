package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Which courses are advised before which. */
class ModulePrerequisiteTest extends IntegrationTest {

    private String officer;
    private String employee;
    private long basics;
    private long advanced;
    private long expert;

    @BeforeEach
    void courses() throws Exception {
        officer = signedIn("ADM-1", Role.ADMIN);
        employee = signedIn("E-1", Role.USER);
        basics = course("Test Basics");
        advanced = course("Test Advanced");
        expert = course("Test Expert");
    }

    /** Other test classes expect only the courses that come with the database. */
    @AfterEach
    void removeCourses() {
        jdbc.update("delete from module_prerequisite");
        jdbc.update("delete from enrollment");
        jdbc.update("delete from training_module where module_name like 'Test %'");
    }

    @Test
    void officersSetTheListAndEveryoneCanReadIt() throws Exception {
        require(officer, expert, basics, advanced).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                // Sorted by name.
                .andExpect(jsonPath("$[0].module").value("Test Advanced"))
                .andExpect(jsonPath("$[1].moduleId").value(basics));
        // Replacing with an overlapping list works.
        require(officer, expert, basics).andExpect(status().isOk());
        read(employee, expert).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].active").value(true));
        require(officer, expert).andExpect(status().isOk());
        read(employee, expert).andExpect(jsonPath("$.length()").value(0));

        require(employee, expert, basics).andExpect(status().isForbidden());
        mvc.perform(get("/api/training-modules/" + expert + "/prerequisites"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refusesListsThatMakeNoSense() throws Exception {
        require(officer, expert, expert).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A course cannot require itself"));
        require(officer, expert, basics, basics).andExpect(status().isBadRequest());
        require(officer, expert, 999_999L).andExpect(status().isBadRequest());
        save(officer, expert, Map.of()).andExpect(status().isBadRequest());
        save(officer, expert, Map.of("moduleIds", java.util.Collections.singletonList(null)))
                .andExpect(status().isBadRequest());
        save(officer, expert, Map.of("moduleIds", java.util.Collections.nCopies(11, basics)))
                .andExpect(status().isBadRequest());
        require(officer, 999_999L, basics).andExpect(status().isNotFound());
        read(employee, 999_999L).andExpect(status().isNotFound());
    }

    @Test
    void refusesLoopsAndKeepsWhatWasThere() throws Exception {
        require(officer, advanced, basics).andExpect(status().isOk());
        require(officer, expert, advanced).andExpect(status().isOk());

        require(officer, basics, advanced).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "That would create a loop: Test Basics requires Test Advanced requires Test Basics"));
        require(officer, basics, expert).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString(
                        "Test Basics requires Test Expert requires Test Advanced requires Test Basics")));

        read(employee, basics).andExpect(jsonPath("$.length()").value(0));
        assertEquals(2, links());
    }

    @Test
    void twoChangesAtTheSameMomentCannotFormALoop() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int attempt = 0; attempt < 20; attempt++) {
                jdbc.update("delete from module_prerequisite");
                CountDownLatch start = new CountDownLatch(1);
                List<Future<Integer>> results = new ArrayList<>();
                for (long[] pair : new long[][]{{basics, advanced}, {advanced, basics}}) {
                    results.add(pool.submit(() -> {
                        start.await();
                        return require(officer, pair[0], pair[1]).andReturn().getResponse().getStatus();
                    }));
                }
                start.countDown();
                List<Integer> statuses = new ArrayList<>();
                for (Future<Integer> result : results) {
                    statuses.add(result.get());
                }
                assertEquals(List.of(200, 409), statuses.stream().sorted().toList(), "attempt " + attempt);
                assertEquals(1, links());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void anInactiveCourseCanStayButNotBeAdded() throws Exception {
        require(officer, expert, basics).andExpect(status().isOk());
        jdbc.update("update training_module set active = false where module_id in (?, ?)", basics, advanced);

        require(officer, expert, basics).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].active").value(false));
        require(officer, expert, basics, advanced).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("no longer offered")));
    }

    @Test
    void protectsACourseOthersRequireAndRemovesACoursesOwnList() throws Exception {
        require(officer, advanced, basics).andExpect(status().isOk());

        remove(basics).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("Other courses require this one")));
        remove(advanced).andExpect(status().isNoContent());
        assertEquals(0, links());
        remove(basics).andExpect(status().isNoContent());
    }

    @Test
    void isAdviceAndNeverBlocksEnrollment() throws Exception {
        require(officer, advanced, basics).andExpect(status().isOk());

        post_("/api/enrollments", employee, Map.of("moduleId", advanced)).andExpect(status().isCreated());
    }

    @Test
    void theAssistantMentionsWhatIsAdvisedFirst() throws Exception {
        require(officer, advanced, basics).andExpect(status().isOk());

        post_("/api/assistant/chat", employee, Map.of("message", "Show me the available training modules"))
                .andExpect(jsonPath("$.reply").value(containsString(
                        "Test Advanced (Refresher), advised after Test Basics")));
    }

    private long course(String name) throws Exception {
        Long type = jdbc.queryForObject(
                "select type_id from training_type where type_name = 'Refresher'", Long.class);
        return createdId(post_("/api/training-modules", officer, Map.of("name", name, "typeId", type)));
    }

    private int links() {
        return jdbc.queryForObject("select count(*) from module_prerequisite", Integer.class);
    }

    private ResultActions require(String token, long module, Long... first) throws Exception {
        return save(token, module, Map.of("moduleIds", List.of(first)));
    }

    private ResultActions save(String token, long module, Object body) throws Exception {
        return mvc.perform(jsonRequest(put("/api/training-modules/" + module + "/prerequisites")
                .header("Authorization", token), body));
    }

    private ResultActions read(String token, long module) throws Exception {
        return get_("/api/training-modules/" + module + "/prerequisites", token);
    }

    private ResultActions remove(long module) throws Exception {
        return mvc.perform(delete("/api/training-modules/" + module).header("Authorization", officer));
    }
}
