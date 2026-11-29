package com.MyNicProject.hrms;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The accounts officer of {@link SkillGapFixture} (10 open points: 6 in financial
 * rules, 4 in cyber security) with courses for those skills. "Treasury" teaches the
 * higher level and is advised after "Financial Rules".
 */
abstract class PlanningFixture extends SkillGapFixture {

    protected long basics;
    protected long treasury;

    @BeforeEach
    void courses() throws Exception {
        basics = module("Financial Rules & Procedures");
        treasury = module("Treasury Integration Systems");
        teaches(basics, rules, 3);
        teaches(treasury, rules, 4);
        put_("/api/training-modules/" + treasury + "/prerequisites", officer, Map.of("moduleIds", List.of(basics)))
                .andExpect(status().isOk());
    }

    protected long module(String name) {
        return modules.findByNameIgnoreCase(name).orElseThrow().getId();
    }

    protected void teaches(long moduleId, long skill, int level) throws Exception {
        put_("/api/training-modules/" + moduleId + "/skills", officer,
                Map.of("skills", List.of(Map.of("skillId", skill, "level", level)))).andExpect(status().isOk());
    }

    protected ResultActions put_(String url, String token, Object body) throws Exception {
        return mvc.perform(jsonRequest(put(url).header("Authorization", token), body));
    }

    protected ResultActions send(String url, String token) throws Exception {
        return mvc.perform(post(url).header("Authorization", token));
    }

    protected ResultActions delete_(String url, String token) throws Exception {
        return mvc.perform(delete(url).header("Authorization", token));
    }

    protected static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    protected static long number(String body, String path) {
        return ((Number) JsonPath.read(body, path)).longValue();
    }

    protected static Map<String, Object> decision(String decision, String note, long version) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("decision", decision);
        request.put("note", note);
        request.put("version", version);
        return request;
    }
}
