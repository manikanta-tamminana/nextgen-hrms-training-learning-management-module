package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.RateLimiter;
import com.MyNicProject.hrms.service.AuthService;
import com.jayway.jsonpath.JsonPath;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Whole application against a real, throw-away PostgreSQL. */
@SpringBootTest(properties = {
        "app.security.jwt-secret=test-only-signing-key-0123456789-abcdefghij",
        "app.security.login-per-minute-per-ip=1000",
        "app.ai.provider=offline"
})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    protected static final String PASSWORD = "Correct-Horse-1";
    protected static final byte[] PDF = "%PDF-1.7\ntest certificate".getBytes();

    static final EmbeddedPostgres POSTGRES = startPostgres();
    protected static final Path UPLOADS = temporaryDirectory();

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JsonMapper json;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected EmployeeRepository employees;
    @Autowired
    protected DepartmentRepository departments;
    @Autowired
    protected TrainingModuleRepository modules;
    @Autowired
    protected InstructorRepository instructors;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected RateLimiter rateLimiter;
    @Autowired
    protected AuthService authService;
    /** The application's own clock, so tests agree with it about "today" in any server zone. */
    @Autowired
    protected Clock clock;

    private static String cachedHash;

    protected Long moduleId;
    protected Long instructorId;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("app.upload.dir", UPLOADS::toString);
    }

    @BeforeEach
    void cleanDatabase() {
        rateLimiter.reset();
        authService.forgetKnownAddresses();
        jdbc.update("delete from audit_event");
        jdbc.update("delete from ai_call");
        jdbc.update("delete from workforce_insight");
        jdbc.update("delete from learning_roadmap");
        jdbc.update("delete from recommendation_run");
        jdbc.update("delete from enrollment");
        jdbc.update("delete from mandatory_training");
        jdbc.update("delete from training_record");
        jdbc.update("delete from employee_skill");
        jdbc.update("delete from employee");
        jdbc.update("delete from instructor");
        jdbc.update("delete from skill_requirement");
        jdbc.update("delete from module_skill");
        jdbc.update("delete from skill");
        jdbc.update("delete from job_role");
        jdbc.update("delete from module_prerequisite");
        moduleId = modules.findByNameIgnoreCase("Cyber Security Awareness").orElseThrow().getId();
        Instructor instructor = new Instructor();
        instructor.setName("Test Instructor");
        instructorId = instructors.save(instructor).getId();
    }

    protected Employee employee(String id, Role role, AccountStatus status) {
        if (cachedHash == null) {
            cachedHash = passwordEncoder.encode(PASSWORD);
        }
        Employee employee = new Employee();
        employee.setEmployeeId(id);
        employee.setName("Name " + id);
        employee.setDepartment(departments.findAllByOrderByNameAsc().get(0));
        employee.setRole(role);
        employee.setAccountStatus(status);
        employee.setPasswordHash(status == AccountStatus.NO_ACCOUNT ? null : cachedHash);
        return employees.save(employee);
    }

    /** Creates an active account and returns its Authorization header value. */
    protected String signedIn(String id, Role role) throws Exception {
        employee(id, role, AccountStatus.ACTIVE);
        return bearer(id, PASSWORD);
    }

    protected String bearer(String id, String password) throws Exception {
        String body = login(id, password).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(body, "$.token");
    }

    protected ResultActions login(String id, String password) throws Exception {
        return mvc.perform(jsonRequest(post("/api/auth/login"), Map.of("employeeId", id, "password", password)));
    }

    protected MockHttpServletRequestBuilder jsonRequest(MockHttpServletRequestBuilder request, Object body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }

    protected ResultActions get_(String url, String token) throws Exception {
        return mvc.perform(get(url).header("Authorization", token));
    }

    protected ResultActions post_(String url, String token, Object body) throws Exception {
        return mvc.perform(jsonRequest(post(url).header("Authorization", token), body));
    }

    protected Map<String, Object> recordData(String status, String certificateNumber) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("moduleId", moduleId);
        data.put("instructorId", instructorId);
        data.put("status", status);
        if (certificateNumber != null) {
            data.put("certificateNumber", certificateNumber);
            data.put("issueDate", LocalDate.now(clock).minusDays(1).toString());
        }
        return data;
    }

    protected MockMultipartFile dataPart(Object data) {
        return new MockMultipartFile("data", "", MediaType.APPLICATION_JSON_VALUE,
                json.writeValueAsBytes(data));
    }

    protected MockMultipartFile pdf() {
        return new MockMultipartFile("certificateFile", "certificate.pdf", "application/pdf", PDF);
    }

    protected ResultActions createRecord(String token, Object data, MockMultipartFile file) throws Exception {
        var request = multipart("/api/training-records").file(dataPart(data));
        if (file != null) {
            request.file(file);
        }
        return mvc.perform(request.header("Authorization", token));
    }

    protected long createdId(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** A review decision quoting the record's current version. */
    protected Map<String, Object> decision(long recordId, String decision, String remarks) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("decision", decision);
        body.put("remarks", remarks);
        body.put("version", jdbc.queryForObject(
                "select version from training_record where record_id = ?", Long.class, recordId));
        return body;
    }

    private static EmbeddedPostgres startPostgres() {
        try {
            return EmbeddedPostgres.builder().start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path temporaryDirectory() {
        try {
            return Files.createTempDirectory("hrms-uploads");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
