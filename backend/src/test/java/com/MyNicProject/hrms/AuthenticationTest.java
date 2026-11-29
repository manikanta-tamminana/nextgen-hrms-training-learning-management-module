package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthenticationTest extends IntegrationTest {

    @Test
    void protectedEndpointsRejectAnonymousAndForgedTokens() throws Exception {
        for (String url : new String[]{"/api/training-records", "/api/employees", "/api/dashboard",
                "/api/departments", "/api/training-modules", "/api/assistant/status"}) {
            mvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
        get_("/api/dashboard", "Bearer eyJhbGciOiJub25lIn0.eyJzdWIiOiJFTVAwMDEifQ.")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyTheDepartmentListIsPublic() throws Exception {
        mvc.perform(get("/api/public/departments")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").exists());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginReturnsTokenAndNeverThePasswordHash() throws Exception {
        employee("E-1", Role.USER, AccountStatus.ACTIVE);
        String body = login("E-1", PASSWORD).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(!body.contains("$2a$") && !body.toLowerCase().contains("passwordhash"));
    }

    @Test
    void wrongPasswordUnknownUserAndDisabledAccountLookTheSame() throws Exception {
        employee("E-1", Role.USER, AccountStatus.ACTIVE);
        employee("E-2", Role.USER, AccountStatus.DISABLED);
        for (var attempt : new String[][]{{"E-1", "wrong-password"}, {"nobody", PASSWORD}, {"E-2", PASSWORD}}) {
            login(attempt[0], attempt[1]).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid employee ID or password"));
        }
    }

    @Test
    void repeatedAttemptsAreRateLimited() throws Exception {
        employee("E-1", Role.USER, AccountStatus.ACTIVE);
        for (int i = 0; i < 10; i++) {
            login("E-1", "wrong-password").andExpect(status().isUnauthorized());
        }
        login("E-1", PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void registrationNeedsApprovalBeforeSignIn() throws Exception {
        Long department = departments.findAllByOrderByNameAsc().get(0).getId();
        var form = Map.of("employeeId", "NEW-1", "name", "New Person",
                "departmentId", department, "password", "A-long-password");

        mvc.perform(jsonRequest(post("/api/auth/register"), form)).andExpect(status().isAccepted());
        mvc.perform(jsonRequest(post("/api/auth/register"), form)).andExpect(status().isConflict());
        login("NEW-1", "A-long-password").andExpect(status().isForbidden());
        // Someone who does not know the password learns nothing.
        login("NEW-1", "another-password").andExpect(status().isUnauthorized());

        String admin = signedIn("ADM-1", Role.ADMIN);
        get_("/api/employees?accountStatus=PENDING", admin).andExpect(jsonPath("$.totalElements").value(1));
        post_("/api/employees/NEW-1/approve", admin, Map.of("role", "USER"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accountStatus").value("ACTIVE"));
        login("NEW-1", "A-long-password").andExpect(status().isOk());
    }

    @Test
    void registrationCannotTakeOverAnExistingAccount() throws Exception {
        employee("ADM-1", Role.ADMIN, AccountStatus.ACTIVE);
        Long department = departments.findAllByOrderByNameAsc().get(0).getId();
        mvc.perform(jsonRequest(post("/api/auth/register"), Map.of("employeeId", "ADM-1", "name", "Attacker",
                "departmentId", department, "password", "attacker-password")))
                .andExpect(status().isConflict());
        login("ADM-1", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void anIdAlreadyInTheDirectoryCannotBeClaimed() throws Exception {
        employee("DIR-1", Role.USER, AccountStatus.NO_ACCOUNT);
        Long department = departments.findAllByOrderByNameAsc().get(0).getId();
        mvc.perform(jsonRequest(post("/api/auth/register"), Map.of("employeeId", "DIR-1", "name", "Someone Else",
                        "departmentId", department, "password", "outsider-password")))
                .andExpect(status().isConflict());
        var directory = employees.findById("DIR-1").orElseThrow();
        assertEquals(AccountStatus.NO_ACCOUNT, directory.getAccountStatus());
        assertNull(directory.getPasswordHash());

        // The officer's route still works.
        String admin = signedIn("ADM-1", Role.ADMIN);
        mvc.perform(jsonRequest(put("/api/employees/DIR-1/account").header("Authorization", admin),
                Map.of("password", "Given-by-officer-1", "role", "USER"))).andExpect(status().isOk());
        login("DIR-1", "Given-by-officer-1").andExpect(status().isOk());
    }

    @Test
    void aRejectedApplicantMayRegisterAgain() throws Exception {
        employee("P-1", Role.USER, AccountStatus.REJECTED);
        Long department = departments.findAllByOrderByNameAsc().get(0).getId();
        mvc.perform(jsonRequest(post("/api/auth/register"), Map.of("employeeId", "P-1", "name", "Second Try",
                        "departmentId", department, "password", "A-long-password")))
                .andExpect(status().isAccepted());
    }

    @Test
    void oneAddressGuessingCannotLockOutTheOwner() throws Exception {
        employee("E-1", Role.USER, AccountStatus.ACTIVE);
        for (int i = 0; i < 10; i++) {
            loginFrom("198.51.100.1", "E-1", "wrong-password").andExpect(status().isUnauthorized());
        }
        for (int i = 0; i < 60; i++) {
            loginFrom("198.51.100.1", "E-1", "wrong-password").andExpect(status().isTooManyRequests());
        }
        loginFrom("203.0.113.7", "E-1", PASSWORD).andExpect(status().isOk());
    }

    @Test
    void guessingFromManyAddressesIsStillLimitedPerAccount() throws Exception {
        employee("E-1", Role.USER, AccountStatus.ACTIVE);
        for (int address = 1; address <= 5; address++) {
            for (int i = 0; i < 10; i++) {
                loginFrom("198.51.100." + address, "E-1", "wrong-password")
                        .andExpect(status().isUnauthorized());
            }
        }
        loginFrom("203.0.113.7", "E-1", PASSWORD).andExpect(status().isTooManyRequests());
    }

    private org.springframework.test.web.servlet.ResultActions loginFrom(String address, String id, String password)
            throws Exception {
        return mvc.perform(jsonRequest(post("/api/auth/login"), Map.of("employeeId", id, "password", password))
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                }));
    }

    @Test
    void rejectedRegistrationCannotSignIn() throws Exception {
        employee("P-1", Role.USER, AccountStatus.PENDING);
        String admin = signedIn("ADM-1", Role.ADMIN);
        post_("/api/employees/P-1/reject", admin, Map.of()).andExpect(status().isOk());
        login("P-1", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidInputListsTheFields() throws Exception {
        mvc.perform(jsonRequest(post("/api/auth/register"),
                        Map.of("employeeId", "bad id!", "name", "", "password", "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.employeeId").exists())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.departmentId").exists());
    }

    @Test
    void disablingAnAccountEndsItsSessionImmediately() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        get_("/api/auth/me", user).andExpect(status().isOk());
        post_("/api/employees/E-1/disable", admin, Map.of()).andExpect(status().isOk());
        get_("/api/auth/me", user).andExpect(status().isUnauthorized());
    }

    @Test
    void changingThePasswordRevokesOldTokens() throws Exception {
        String old = signedIn("E-1", Role.USER);
        post_("/api/auth/change-password", old,
                Map.of("currentPassword", "nope-nope", "newPassword", "Another-pass-2"))
                .andExpect(status().isBadRequest());
        post_("/api/auth/change-password", old,
                Map.of("currentPassword", PASSWORD, "newPassword", "Another-pass-2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").exists());
        get_("/api/auth/me", old).andExpect(status().isUnauthorized());
        login("E-1", PASSWORD).andExpect(status().isUnauthorized());
        login("E-1", "Another-pass-2").andExpect(status().isOk());
    }

    @Test
    void roleIsReadFromTheDatabaseNotFromTheToken() throws Exception {
        String admin = signedIn("ADM-1", Role.ADMIN);
        get_("/api/employees", admin).andExpect(status().isOk());
        jdbc.update("update employee set role = 'USER' where employee_id = 'ADM-1'");
        get_("/api/employees", admin).andExpect(status().isForbidden());
    }

    @Test
    void corsAllowsOnlyTheConfiguredOrigin() throws Exception {
        mvc.perform(options("/api/dashboard").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/dashboard").header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void securityHeadersArePresent() throws Exception {
        mvc.perform(get("/api/public/departments"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().exists("Content-Security-Policy"));
    }
}
