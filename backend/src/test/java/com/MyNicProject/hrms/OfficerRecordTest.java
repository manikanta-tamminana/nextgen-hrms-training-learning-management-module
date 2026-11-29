package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Training records a reporting officer enters for an employee. */
class OfficerRecordTest extends IntegrationTest {

    private String officer;
    private String employee;

    @BeforeEach
    void people() throws Exception {
        officer = signedIn("ADM-1", Role.ADMIN);
        employee = signedIn("E-1", Role.USER);
    }

    @Test
    void anOfficerEntersARecordThatBelongsToTheEmployee() throws Exception {
        long id = createdId(createRecord(officer, forEmployee("E-1", "IN_PROGRESS", null), null)
                .andExpect(jsonPath("$.employeeId").value("E-1"))
                .andExpect(jsonPath("$.enteredByOfficer").value(true)));

        get_("/api/training-records", employee).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/training-records/" + id + "/history", employee)
                .andExpect(jsonPath("$.items[0].action").value("RECORD_CREATED"))
                .andExpect(jsonPath("$.items[0].actorId").value("ADM-1"))
                .andExpect(jsonPath("$.items[0].employeeId").value("E-1"));
        // The employee owns it and may work on it.
        update(employee, id).andExpect(status().isOk()).andExpect(jsonPath("$.remarks").value("Updated"));
    }

    @Test
    void anyOfficerMayManageWhatAnOfficerEntered() throws Exception {
        String second = signedIn("ADM-2", Role.ADMIN);
        long id = createdId(createRecord(officer, forEmployee("E-1", "IN_PROGRESS", null), null));

        update(second, id).andExpect(status().isOk());
        Map<String, Object> certificate = Map.of("certificateNumber", "OFF-1",
                "issueDate", LocalDate.now(clock).minusDays(1).toString());
        mvc.perform(multipart("/api/training-records/" + id + "/certificate").file(dataPart(certificate))
                        .file(pdf()).header("Authorization", second))
                .andExpect(status().isOk()).andExpect(jsonPath("$.displayStatus").value("UNDER_REVIEW"));
        // Entering a certificate does not approve it.
        post_("/api/training-records/" + id + "/review", officer, decision(id, "APPROVED", null))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/training-records/" + id).header("Authorization", officer))
                .andExpect(status().isConflict());
    }

    @Test
    void anOfficerMayRemoveTheirEntryBeforeApproval() throws Exception {
        long id = createdId(createRecord(officer, forEmployee("E-1", "COMPLETED", "OFF-2"), pdf()));

        mvc.perform(delete("/api/training-records/" + id).header("Authorization", officer))
                .andExpect(status().isNoContent());
        get_("/api/audit-events?employeeId=E-1&action=RECORD_DELETED", officer)
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void officersStillCannotChangeWhatTheEmployeeEntered() throws Exception {
        long id = createdId(createRecord(employee, recordData("IN_PROGRESS", null), null)
                .andExpect(jsonPath("$.enteredByOfficer").value(false)));

        update(officer, id).andExpect(status().isForbidden());
        mvc.perform(delete("/api/training-records/" + id).header("Authorization", officer))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyOfficersMayNameSomeoneElse() throws Exception {
        signedIn("E-2", Role.USER);
        // Ignored for an employee: the record is still their own.
        createRecord(employee, forEmployee("E-2", "IN_PROGRESS", null), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeId").value("E-1"))
                .andExpect(jsonPath("$.enteredByOfficer").value(false));
        createRecord(officer, forEmployee("ADM-1", "IN_PROGRESS", null), null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.enteredByOfficer").value(false));
    }

    @Test
    void refusesUnknownAndInactiveEmployeesAndDuplicates() throws Exception {
        createRecord(officer, forEmployee("NOBODY", "IN_PROGRESS", null), null).andExpect(status().isBadRequest());
        employee("P-1", Role.USER, AccountStatus.PENDING);
        employee("D-1", Role.USER, AccountStatus.DISABLED);
        employee("N-1", Role.USER, AccountStatus.NO_ACCOUNT);
        createRecord(officer, forEmployee("P-1", "IN_PROGRESS", null), null).andExpect(status().isConflict());
        createRecord(officer, forEmployee("D-1", "IN_PROGRESS", null), null).andExpect(status().isConflict());
        createRecord(officer, forEmployee("N-1", "IN_PROGRESS", null), null).andExpect(status().isCreated());
        createRecord(officer, forEmployee("N-1", "IN_PROGRESS", null), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("This employee already has")));
    }

    @Test
    void textThatCannotBeStoredIsABadRequest() throws Exception {
        post_("/api/departments", officer, Map.of("name", "Bad\u0000name")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("cannot be stored")));
    }

    private Map<String, Object> forEmployee(String id, String status, String certificate) {
        Map<String, Object> data = new LinkedHashMap<>(recordData(status, certificate));
        data.put("employeeId", id);
        return data;
    }

    private ResultActions update(String token, long id) throws Exception {
        return mvc.perform(jsonRequest(put("/api/training-records/" + id).header("Authorization", token),
                Map.of("moduleId", moduleId, "instructorId", instructorId, "remarks", "Updated")));
    }
}
