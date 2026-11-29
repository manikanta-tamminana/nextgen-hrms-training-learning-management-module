package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Every endpoint the application has, checked for who may call it and for how it
 * treats nonsense. The list is read from the running application, so a new
 * endpoint fails this test until someone has decided who may use it.
 */
class ApiSurfaceTest extends IntegrationTest {

    private enum Access { PUBLIC, SIGNED_IN, OFFICER }

    private static final Set<String> PUBLIC = Set.of(
            "POST /api/auth/login", "POST /api/auth/register", "GET /api/public/departments");

    /** Signed in is enough; ownership is checked inside. */
    private static final Set<String> SIGNED_IN = Set.of(
            "GET /api/auth/me", "POST /api/auth/change-password",
            "GET /api/dashboard",
            "GET /api/departments", "GET /api/training-types", "GET /api/instructors", "GET /api/training-modules",
            "GET /api/job-roles", "GET /api/skills",
            "GET /api/training-modules/{moduleId}/skills", "GET /api/training-modules/{moduleId}/prerequisites",
            "GET /api/training-records", "POST /api/training-records", "GET /api/training-records/{id}",
            "PUT /api/training-records/{id}", "DELETE /api/training-records/{id}",
            "POST /api/training-records/{id}/certificate", "GET /api/training-records/{id}/certificate",
            "GET /api/training-records/{id}/history",
            "GET /api/employees/{employeeId}", "GET /api/employees/{employeeId}/skills",
            "PUT /api/employees/{employeeId}/skills/{skillId}/self",
            "GET /api/employees/{employeeId}/skill-gaps", "GET /api/employees/{employeeId}/training-plan",
            "POST /api/enrollments", "DELETE /api/enrollments/{id}",
            "POST /api/employees/{employeeId}/recommendation-runs",
            "GET /api/employees/{employeeId}/recommendation-runs",
            "GET /api/employees/{employeeId}/recommendation-runs/latest",
            "GET /api/recommendation-runs/{runId}", "POST /api/recommendation-runs/{runId}/explanations",
            "POST /api/employees/{employeeId}/roadmaps", "GET /api/employees/{employeeId}/roadmaps",
            "GET /api/employees/{employeeId}/roadmaps/latest", "GET /api/roadmaps/{id}",
            "POST /api/roadmaps/{id}/guidance",
            "GET /api/assistant/status", "POST /api/assistant/chat", "GET /api/ai/status");

    /** Reporting officers only. */
    private static final Set<String> OFFICER = Set.of(
            "POST /api/departments", "PUT /api/departments/{id}", "DELETE /api/departments/{id}",
            "POST /api/training-types", "PUT /api/training-types/{id}", "DELETE /api/training-types/{id}",
            "POST /api/instructors", "PUT /api/instructors/{id}", "DELETE /api/instructors/{id}",
            "POST /api/training-modules", "PUT /api/training-modules/{id}", "DELETE /api/training-modules/{id}",
            "POST /api/job-roles", "PUT /api/job-roles/{id}", "DELETE /api/job-roles/{id}",
            "POST /api/skills", "PUT /api/skills/{id}", "DELETE /api/skills/{id}",
            "GET /api/skill-requirements", "POST /api/skill-requirements",
            "PUT /api/skill-requirements/{id}", "DELETE /api/skill-requirements/{id}",
            "PUT /api/training-modules/{moduleId}/skills", "PUT /api/training-modules/{moduleId}/prerequisites",
            "PUT /api/employees/{employeeId}/skills/{skillId}/verified",
            "GET /api/employees", "POST /api/employees", "PUT /api/employees/{employeeId}",
            "POST /api/employees/{employeeId}/approve", "POST /api/employees/{employeeId}/reject",
            "PUT /api/employees/{employeeId}/account", "POST /api/employees/{employeeId}/disable",
            "POST /api/training-records/{id}/review",
            "GET /api/mandatory-training", "POST /api/mandatory-training",
            "PUT /api/mandatory-training/{id}", "DELETE /api/mandatory-training/{id}",
            "GET /api/training-compliance", "GET /api/skill-gaps", "GET /api/skills/{skillId}/gaps",
            "GET /api/recommendations", "POST /api/recommendations/{id}/review",
            "GET /api/roadmaps", "POST /api/roadmaps/{id}/review",
            "GET /api/workforce/metrics", "POST /api/workforce/insights", "GET /api/workforce/insights",
            "GET /api/workforce/insights/{id}", "POST /api/workforce/insights/{id}/interpretation",
            "GET /api/audit-events", "GET /api/ai/usage");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    private String officer;
    private String employee;

    @BeforeEach
    void people() throws Exception {
        officer = signedIn("ADM-1", Role.ADMIN);
        employee = signedIn("E-1", Role.USER);
    }

    @Test
    void everyEndpointHasADecidedAudience() {
        Set<String> declared = new TreeSet<>();
        declared.addAll(PUBLIC);
        declared.addAll(SIGNED_IN);
        declared.addAll(OFFICER);
        assertEquals(PUBLIC.size() + SIGNED_IN.size() + OFFICER.size(), declared.size(), "listed twice");
        assertEquals(declared, new TreeSet<>(endpoints()));
    }

    /** The screens are checked against this file, so it must describe what really runs. */
    @Test
    void thePublishedApiDescriptionIsUpToDate() throws Exception {
        var paths = json.readTree(java.nio.file.Files.readString(java.nio.file.Path.of("..", "docs", "openapi.json")))
                .get("paths");
        Set<String> described = new TreeSet<>();
        paths.propertyNames().forEach(path -> paths.get(path).propertyNames()
                .forEach(method -> described.add(method.toUpperCase(Locale.ROOT) + " " + path)));

        assertEquals(new TreeSet<>(endpoints()), described, "regenerate docs/openapi.json");
    }

    @Test
    void refusesVisitorsWhoAreNotSignedIn() throws Exception {
        for (String endpoint : endpoints()) {
            if (access(endpoint) == Access.PUBLIC) {
                continue;
            }
            assertEquals(401, call(endpoint, "1", null, "{}"), endpoint);
            assertEquals(401, call(endpoint, "1", "Bearer not-a-token", "{}"), endpoint + " with a bad token");
        }
    }

    @Test
    void refusesEmployeesEveryOfficerEndpoint() throws Exception {
        for (String endpoint : endpoints()) {
            if (access(endpoint) != Access.OFFICER) {
                continue;
            }
            // A request that would be valid in shape, so that the refusal is about the role.
            int status = call(endpoint, "1", employee, validBody(endpoint));
            assertEquals(403, status, endpoint);
        }
    }

    @Test
    void hidesOtherPeoplesThingsFromEmployees() throws Exception {
        String other = signedIn("E-2", Role.USER);
        long record = createdId(createRecord(employee, recordData("COMPLETED", "IDOR-1"), pdf()));
        long run = number("/api/employees/E-1/recommendation-runs");
        long roadmap = number("/api/employees/E-1/roadmaps");
        long enrollment = com.jayway.jsonpath.JsonPath.<Integer>read(post_("/api/enrollments", officer,
                        Map.of("employeeId", "E-1", "moduleId",
                                modules.findByNameIgnoreCase("RTI Act Compliance").orElseThrow().getId()))
                .andReturn().getResponse().getContentAsString(), "$.items[0].enrollmentId");
        String person = "/api/employees/E-1";

        for (String[] attempt : new String[][]{
                {"GET", "/api/training-records/" + record}, {"DELETE", "/api/training-records/" + record},
                {"GET", "/api/training-records/" + record + "/certificate"},
                {"GET", "/api/training-records/" + record + "/history"},
                {"GET", person}, {"GET", person + "/skills"}, {"GET", person + "/skill-gaps"},
                {"GET", person + "/training-plan"},
                {"GET", person + "/recommendation-runs"}, {"GET", person + "/recommendation-runs/latest"},
                {"POST", person + "/recommendation-runs"},
                {"GET", "/api/recommendation-runs/" + run}, {"POST", "/api/recommendation-runs/" + run + "/explanations"},
                {"GET", person + "/roadmaps"}, {"GET", person + "/roadmaps/latest"}, {"POST", person + "/roadmaps"},
                {"GET", "/api/roadmaps/" + roadmap}, {"POST", "/api/roadmaps/" + roadmap + "/guidance"},
                {"DELETE", "/api/enrollments/" + enrollment}}) {
            int status = mvc.perform(request(HttpMethod.valueOf(attempt[0]), attempt[1])
                    .header("Authorization", other)).andReturn().getResponse().getStatus();
            assertEquals(404, status, attempt[0] + " " + attempt[1]);
        }
        // The list shows only the caller's own records, whatever is asked for.
        get_("/api/training-records?employeeId=E-1&q=E-1", other)
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.totalElements").value(0));
        assertEquals(1, jdbc.queryForObject("select count(*) from training_record", Integer.class));
        assertEquals(1, jdbc.queryForObject("select count(*) from enrollment", Integer.class));
    }

    @Test
    void neverAnswersNonsenseWithAServerError() throws Exception {
        String longText = "x".repeat(20_000);
        List<String> bodies = List.of("", "{", "[]", "null", "42", "\"text\"", "{}", "{\"unknown\":true}",
                "{\"name\":\"" + longText + "\"}",
                "{\"name\":123,\"typeId\":\"abc\",\"moduleId\":\"abc\",\"level\":\"high\",\"decision\":\"MAYBE\","
                        + "\"version\":-1,\"moduleIds\":\"1\",\"skills\":{},\"history\":\"no\",\"message\":[]}",
                "{\"name\":\"a\\u0000b\",\"employeeId\":\"a\\u0000b\",\"password\":\"a\\u0000b\","
                        + "\"currentPassword\":\"x\",\"newPassword\":\"y\",\"message\":\"a\\u0000b\","
                        + "\"note\":\"a\\u0000b\",\"description\":\"a\\u0000b\",\"remarks\":\"a\\u0000b\"}",
                "{\"moduleId\":9223372036854775807,\"departmentId\":-5,\"jobRoleId\":0,\"skillId\":999999,"
                        + "\"requiredLevel\":99,\"importance\":-1,\"dueWithinDays\":100000,\"dueDate\":\"0000-13-99\","
                        + "\"startDate\":\"+999999999-12-31\",\"typeId\":999999}");
        List<String> pathValues = List.of("1", "0", "-1", "999999999999", "9223372036854775808", "abc", "E-1",
                "a%00b");
        String query = "?page=-5&size=1000000&sort=password_hash&direction=sideways&status=NOPE&q=%25%27%22%00"
                + "&departmentId=abc&jobRoleId=-1&entityType=NOPE&action=NOPE&days=abc&includeMet=maybe"
                + "&explain=maybe&guidance=maybe&interpret=maybe&entityId=%00&employeeId=%00&moduleId=x";
        List<String> failures = new ArrayList<>();
        for (String endpoint : endpoints()) {
            for (String value : pathValues) {
                for (String token : List.of(officer, employee)) {
                    check(failures, endpoint, value, token, "{}", "");
                }
                rateLimiter.reset();
                check(failures, endpoint, value, officer, "{}", query);
            }
            if (endpoint.startsWith("POST ") || endpoint.startsWith("PUT ")) {
                for (String body : bodies) {
                    rateLimiter.reset();
                    check(failures, endpoint, "1", officer, body, "");
                    check(failures, endpoint, "E-1", employee, body, "");
                }
            }
        }
        assertTrue(failures.isEmpty(), String.join("\n", failures.stream().distinct().limit(40).toList()));
    }

    // ---------------------------------------------------------- helpers

    private void check(List<String> failures, String endpoint, String value, String token, String body,
                       String query) throws Exception {
        // Signing out or disabling the callers would make the rest of the run meaningless.
        if (endpoint.equals("POST /api/auth/change-password") && body.contains("currentPassword")) {
            return;
        }
        int status;
        String response;
        try {
            var result = perform(endpoint, value, token, body, query).andReturn().getResponse();
            status = result.getStatus();
            response = result.getContentAsString();
        } catch (Exception e) {
            // The test client refuses some addresses before they reach the application.
            if (e instanceof IllegalArgumentException
                    || e.getClass().getName().contains("RequestRejected")) {
                return;
            }
            failures.add(endpoint + " [" + value + "] threw " + e.getClass().getSimpleName());
            return;
        }
        if (status >= 500) {
            failures.add(status + " " + endpoint + " [" + value + "] " + abbreviate(body) + (query.isEmpty() ? "" : " ?…"));
        } else if (status >= 400 && (response.contains("Exception") || response.contains("org.springframework")
                || response.contains("select "))) {
            failures.add("leaks detail: " + endpoint + " " + abbreviate(response));
        }
    }

    private static String abbreviate(String text) {
        return text.length() > 70 ? text.substring(0, 70) + "…" : text;
    }

    private Set<String> endpoints() {
        Set<String> found = new TreeSet<>();
        mappings.getHandlerMethods().keySet().forEach(info -> info.getPathPatternsCondition().getPatternValues()
                .forEach(path -> info.getMethodsCondition().getMethods().forEach(method -> {
                    if (path.startsWith("/api/")) {
                        found.add(method.name() + " " + path);
                    }
                })));
        return found;
    }

    private static Access access(String endpoint) {
        return PUBLIC.contains(endpoint) ? Access.PUBLIC
                : OFFICER.contains(endpoint) ? Access.OFFICER : Access.SIGNED_IN;
    }

    private int call(String endpoint, String value, String token, String body) throws Exception {
        return perform(endpoint, value, token, body, "").andReturn().getResponse().getStatus();
    }

    private org.springframework.test.web.servlet.ResultActions perform(String endpoint, String value, String token,
                                                                      String body, String query) throws Exception {
        String[] parts = endpoint.split(" ");
        String url = parts[1].replaceAll("\\{[^}]+}", value) + query;
        boolean upload = parts[0].equals("POST")
                && (parts[1].equals("/api/training-records") || parts[1].endsWith("/certificate"));
        if (upload) {
            var builder = multipart(java.net.URI.create(url))
                    .file(new MockMultipartFile("data", "", MediaType.APPLICATION_JSON_VALUE, body.getBytes()))
                    .file(new MockMultipartFile("certificateFile", "a.pdf", "application/pdf", PDF));
            if (token != null) {
                builder.header("Authorization", token);
            }
            return mvc.perform(builder);
        }
        var builder = request(HttpMethod.valueOf(parts[0]), java.net.URI.create(url));
        if (token != null) {
            builder.header("Authorization", token);
        }
        if (!parts[0].equals("GET") && !parts[0].equals("DELETE")) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(builder);
    }

    /** Enough for the request to pass validation, which happens before the role is checked. */
    private String validBody(String endpoint) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Name");
        body.put("employeeId", "E-9");
        body.put("departmentId", 1);
        body.put("typeId", 1);
        body.put("moduleId", 1);
        body.put("skillId", 1);
        body.put("jobRoleId", 1);
        body.put("requiredLevel", 1);
        body.put("importance", 1);
        body.put("level", 1);
        body.put("skills", List.of());
        body.put("moduleIds", List.of());
        body.put("role", "USER");
        body.put("password", "Valid-Password-1");
        body.put("decision", "APPROVED");
        body.put("version", 0);
        body.put("dueWithinDays", 1);
        return json.writeValueAsString(body);
    }

    private long number(String url) throws Exception {
        String created = mvc.perform(request(HttpMethod.POST, url).header("Authorization", employee))
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.<Integer>read(created, "$.id");
    }
}
