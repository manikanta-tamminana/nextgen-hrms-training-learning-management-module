package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The history of changes, contact privacy and sign-in lock-out. */
class AuditAndPrivacyTest extends IntegrationTest {

    @Test
    void keepsEveryDecisionAboutACertificate() throws Exception {
        String officer = signedIn("ADM-1", Role.ADMIN);
        String owner = signedIn("E-1", Role.USER);
        long id = createdId(createRecord(owner, recordData("COMPLETED", "OLD-1"), pdf()));
        post_("/api/training-records/" + id + "/review", officer, decision(id, "INVALID", "Unreadable scan"))
                .andExpect(status().isOk());
        mvc.perform(multipart("/api/training-records/" + id + "/certificate")
                        .file(dataPart(Map.of("certificateNumber", "NEW-2",
                                "issueDate", java.time.LocalDate.now(clock).minusDays(1).toString())))
                        .file(pdf()).header("Authorization", owner))
                .andExpect(status().isOk());
        post_("/api/training-records/" + id + "/review", officer, decision(id, "APPROVED", null))
                .andExpect(status().isOk());

        get_("/api/training-records/" + id + "/history", owner).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].action").value(contains("RECORD_APPROVED", "CERTIFICATE_SUBMITTED",
                        "RECORD_REJECTED", "RECORD_CREATED")))
                // The earlier certificate and the reason survive the resubmission.
                .andExpect(jsonPath("$.items[2].details").value(containsString("OLD-1")))
                .andExpect(jsonPath("$.items[2].details").value(containsString("Unreadable scan")))
                .andExpect(jsonPath("$.items[2].actorId").value("ADM-1"))
                .andExpect(jsonPath("$.items[0].details").value(containsString("NEW-2")));
        get_("/api/training-records/" + id + "/history", signedIn("E-2", Role.USER)).andExpect(status().isNotFound());
        get_("/api/audit-events?entityType=TRAINING_RECORD&entityId=" + id, officer)
                .andExpect(jsonPath("$.totalElements").value(4));
        get_("/api/audit-events", owner).andExpect(status().isForbidden());
    }

    @Test
    void recordsAccountChangesWithoutPasswords() throws Exception {
        String officer = signedIn("ADM-1", Role.ADMIN);
        String owner = signedIn("E-1", Role.USER);
        post_("/api/auth/change-password", owner,
                Map.of("currentPassword", PASSWORD, "newPassword", "Brand-New-Secret-9")).andExpect(status().isOk());
        send("/api/employees/E-1/disable", officer).andExpect(status().isOk());

        String events = get_("/api/audit-events?employeeId=E-1&size=100", officer)
                .andExpect(jsonPath("$.items[*].action").value(contains("ACCOUNT_DISABLED", "PASSWORD_CHANGED")))
                .andReturn().getResponse().getContentAsString();

        org.junit.jupiter.api.Assertions.assertFalse(events.contains("Brand-New-Secret-9"));
        org.junit.jupiter.api.Assertions.assertFalse(events.contains(PASSWORD));
        assertEquals(0, jdbc.queryForObject(
                "select count(*) from audit_event where details like '%Secret%'", Integer.class));
    }

    @Test
    void aRefusedChangeLeavesNoEvent() throws Exception {
        String officer = signedIn("ADM-1", Role.ADMIN);
        send("/api/employees/ADM-1/disable", officer).andExpect(status().isBadRequest());

        get_("/api/audit-events", officer).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void onlyOfficersSeeInstructorEmailAddresses() throws Exception {
        String officer = signedIn("ADM-1", Role.ADMIN);
        String user = signedIn("E-1", Role.USER);
        post_("/api/instructors", officer, Map.of("name", "Contactable", "email", "contact@example.org"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value("contact@example.org"));

        get_("/api/instructors", officer)
                .andExpect(jsonPath("$[?(@.name == 'Contactable')].email").value(contains("contact@example.org")));
        get_("/api/instructors", user)
                .andExpect(jsonPath("$[?(@.name == 'Contactable')].email").value(contains(nullValue())));
    }

    @Test
    void strangersCannotLockTheOwnerOutOfTheirUsualAddress() throws Exception {
        employee("E-1", Role.USER, com.MyNicProject.hrms.entity.AccountStatus.ACTIVE);
        signIn("10.0.0.1", PASSWORD).andExpect(status().isOk());

        // Five addresses use up the account-wide allowance with wrong guesses.
        for (int address = 0; address < 5; address++) {
            for (int attempt = 0; attempt < 10; attempt++) {
                signIn("198.51.100." + address, "Wrong-Password-1");
            }
        }

        signIn("203.0.113.9", PASSWORD).andExpect(status().isTooManyRequests());
        signIn("10.0.0.1", PASSWORD).andExpect(status().isOk());
        // The usual address still has its own limit on guesses.
        for (int attempt = 0; attempt < 10; attempt++) {
            signIn("10.0.0.1", "Wrong-Password-1");
        }
        signIn("10.0.0.1", PASSWORD).andExpect(status().isTooManyRequests());
    }

    private ResultActions send(String url, String token) throws Exception {
        return mvc.perform(post(url).header("Authorization", token));
    }

    private ResultActions signIn(String address, String password) throws Exception {
        return mvc.perform(jsonRequest(post("/api/auth/login"), Map.of("employeeId", "E-1", "password", password))
                .with(request -> {
                    request.setRemoteAddr(address);
                    return request;
                }));
    }
}
