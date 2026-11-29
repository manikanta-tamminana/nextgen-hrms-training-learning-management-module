package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthorizationTest extends IntegrationTest {

    @Test
    void employeesCannotUseAdministratorEndpoints() throws Exception {
        String user = signedIn("E-1", Role.USER);
        signedIn("E-2", Role.USER);

        get_("/api/employees", user).andExpect(status().isForbidden());
        post_("/api/employees", user, Map.of("employeeId", "X-1", "name", "X", "departmentId", 1))
                .andExpect(status().isForbidden());
        post_("/api/employees/E-2/disable", user, Map.of()).andExpect(status().isForbidden());
        mvc.perform(jsonRequest(put("/api/employees/E-1/account").header("Authorization", user),
                Map.of("password", "Escalate-me-1", "role", "ADMIN"))).andExpect(status().isForbidden());
        post_("/api/departments", user, Map.of("name", "Mine")).andExpect(status().isForbidden());
        post_("/api/training-types", user, Map.of("name", "Mine")).andExpect(status().isForbidden());
        post_("/api/instructors", user, Map.of("name", "Mine")).andExpect(status().isForbidden());
        post_("/api/training-modules", user, Map.of("name", "Mine", "typeId", 1))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/training-modules/" + moduleId).header("Authorization", user))
                .andExpect(status().isForbidden());
        post_("/api/training-records/1/review", user, Map.of("decision", "APPROVED", "version", 0))
                .andExpect(status().isForbidden());
    }

    @Test
    void employeesSeeOnlyTheirOwnRecords() throws Exception {
        String owner = signedIn("E-1", Role.USER);
        String other = signedIn("E-2", Role.USER);
        long id = createdId(createRecord(owner, recordData("COMPLETED", "C-1"), pdf()));

        get_("/api/training-records", other).andExpect(jsonPath("$.totalElements").value(0));
        // Filters cannot widen the scope.
        get_("/api/training-records?employeeId=E-1&q=Name", other).andExpect(jsonPath("$.totalElements").value(0));
        get_("/api/training-records/" + id, other).andExpect(status().isNotFound());
        get_("/api/training-records/" + id + "/certificate", other).andExpect(status().isNotFound());
        mvc.perform(delete("/api/training-records/" + id).header("Authorization", other))
                .andExpect(status().isNotFound());
        mvc.perform(multipart("/api/training-records/" + id + "/certificate")
                        .file(dataPart(Map.of("certificateNumber", "C-2", "issueDate", "2025-01-01")))
                        .file(pdf()).header("Authorization", other))
                .andExpect(status().isNotFound());
        get_("/api/dashboard", other).andExpect(jsonPath("$.totalRecords").value(0))
                .andExpect(jsonPath("$.activeEmployees").isEmpty());
        get_("/api/employees/E-1", other).andExpect(status().isNotFound());
        get_("/api/employees/E-2", other).andExpect(status().isOk());
    }

    @Test
    void administratorsSeeEverythingButCannotAlterOthersRecords() throws Exception {
        String owner = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        long id = createdId(createRecord(owner, recordData("IN_PROGRESS", null), null));

        get_("/api/training-records", admin).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/training-records/" + id, admin).andExpect(status().isOk());
        mvc.perform(delete("/api/training-records/" + id).header("Authorization", admin))
                .andExpect(status().isForbidden());
        mvc.perform(jsonRequest(put("/api/training-records/" + id).header("Authorization", admin),
                        Map.of("moduleId", moduleId, "instructorId", instructorId)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aSubmittedEmployeeIdIsIgnored() throws Exception {
        String user = signedIn("E-1", Role.USER);
        signedIn("E-2", Role.USER);
        var data = recordData("IN_PROGRESS", null);
        data.put("employeeId", "E-2");
        createRecord(user, data, null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeId").value("E-1"));
    }

    @Test
    void administratorsCannotChangeTheirOwnAccess() throws Exception {
        String admin = signedIn("ADM-1", Role.ADMIN);
        post_("/api/employees/ADM-1/disable", admin, Map.of()).andExpect(status().isBadRequest());
    }
}
