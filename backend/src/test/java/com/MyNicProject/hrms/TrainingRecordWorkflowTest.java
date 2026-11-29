package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TrainingRecordWorkflowTest extends IntegrationTest {

    @Test
    void fullLifecycleFromInProgressToApproved() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        long id = createdId(createRecord(user, recordData("IN_PROGRESS", null), null));

        post_("/api/training-records/" + id + "/review", admin, decision(id, "APPROVED", null))
                .andExpect(status().isConflict());

        submit(user, id, "CERT-1").andExpect(status().isOk())
                .andExpect(jsonPath("$.displayStatus").value("UNDER_REVIEW"));
        submit(user, id, "CERT-2").andExpect(status().isConflict());
        // Nothing may change under the reviewer's feet.
        mvc.perform(jsonRequest(put("/api/training-records/" + id).header("Authorization", user),
                        Map.of("moduleId", moduleId, "instructorId", instructorId,
                                "certificateNumber", "SWAPPED", "issueDate", "2025-01-01")))
                .andExpect(status().isConflict());

        post_("/api/training-records/" + id + "/review", admin, decision(id, "INVALID", null))
                .andExpect(status().isBadRequest());
        post_("/api/training-records/" + id + "/review", admin,
                decision(id, "INVALID", "Unreadable scan"))
                .andExpect(jsonPath("$.displayStatus").value("REJECTED"))
                .andExpect(jsonPath("$.adminRemarks").value("Unreadable scan"))
                .andExpect(jsonPath("$.reviewedBy").value("Name ADM-1"));

        String firstFile = storedPath(id);
        submit(user, id, "CERT-3").andExpect(jsonPath("$.displayStatus").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.adminRemarks").isEmpty());
        assertFalse(Files.exists(UPLOADS.resolve(firstFile)), "replaced file is removed");

        post_("/api/training-records/" + id + "/review", admin, decision(id, "APPROVED", null))
                .andExpect(jsonPath("$.displayStatus").value("COMPLETED"));
        mvc.perform(jsonRequest(put("/api/training-records/" + id).header("Authorization", user),
                        Map.of("moduleId", moduleId, "instructorId", instructorId)))
                .andExpect(status().isConflict());
    }

    @Test
    void certificateIsStoredAndDownloadedUnchanged() throws Exception {
        String user = signedIn("E-1", Role.USER);
        long id = createdId(createRecord(user, recordData("COMPLETED", "CERT-1"), pdf()));

        get_("/api/training-records/" + id, user)
                .andExpect(jsonPath("$.hasCertificate").value(true))
                .andExpect(jsonPath("$.fileName").value("certificate.pdf"))
                .andExpect(jsonPath("$.filePath").doesNotExist());
        get_("/api/training-records/" + id + "/certificate", user)
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(PDF))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment")));
        assertEquals("application/pdf",
                jdbc.queryForObject("select file_type from training_record where record_id = ?", String.class, id));
    }

    @Test
    void deletingARecordRemovesItsFile() throws Exception {
        String user = signedIn("E-1", Role.USER);
        long id = createdId(createRecord(user, recordData("COMPLETED", "CERT-1"), pdf()));
        String file = storedPath(id);
        assertTrue(Files.exists(UPLOADS.resolve(file)));
        mvc.perform(delete("/api/training-records/" + id).header("Authorization", user))
                .andExpect(status().isNoContent());
        assertFalse(Files.exists(UPLOADS.resolve(file)));
        get_("/api/training-records/" + id, user).andExpect(status().isNotFound());
    }

    @Test
    void filesAreJudgedByContentNotByWhatTheBrowserClaims() throws Exception {
        String user = signedIn("E-1", Role.USER);
        var disguised = new MockMultipartFile("certificateFile", "evil.pdf", "application/pdf",
                "<script>alert(1)</script>".getBytes());
        var wrongExtension = new MockMultipartFile("certificateFile", "page.html", "application/pdf", PDF);
        createRecord(user, recordData("COMPLETED", "C-1"), disguised).andExpect(status().isBadRequest());
        createRecord(user, recordData("COMPLETED", "C-1"), wrongExtension).andExpect(status().isBadRequest());
    }

    @Test
    void pathTraversalInTheFileNameStaysInsideTheUploadFolder() throws Exception {
        String user = signedIn("E-1", Role.USER);
        var sneaky = new MockMultipartFile("certificateFile", "../../../escape.pdf", "application/pdf", PDF);
        long id = createdId(createRecord(user, recordData("COMPLETED", "C-1"), sneaky));
        String stored = storedPath(id);
        assertEquals(Path.of(stored).getFileName().toString(), stored);
        assertEquals("escape.pdf",
                jdbc.queryForObject("select file_name from training_record where record_id = ?", String.class, id));
    }

    @Test
    void aTamperedStoredPathCannotReadOtherFiles() throws Exception {
        String user = signedIn("E-1", Role.USER);
        long id = createdId(createRecord(user, recordData("COMPLETED", "C-1"), pdf()));
        jdbc.update("update training_record set file_path = '/etc/hosts' where record_id = ?", id);
        get_("/api/training-records/" + id + "/certificate", user).andExpect(status().isNotFound());
        jdbc.update("update training_record set file_path = '../../etc/hosts' where record_id = ?", id);
        get_("/api/training-records/" + id + "/certificate", user).andExpect(status().isNotFound());
    }

    @Test
    void businessRulesAreEnforcedWithoutLeavingOrphanFiles() throws Exception {
        String user = signedIn("E-1", Role.USER);
        createdId(createRecord(user, recordData("COMPLETED", "DUP-1"), pdf()));
        long filesBefore = fileCount();

        createRecord(user, recordData("COMPLETED", "dup-1"), pdf()).andExpect(status().isConflict());
        createRecord(user, recordData("COMPLETED", "C-2"), null).andExpect(status().isBadRequest());
        createRecord(user, recordData("IN_PROGRESS", null), pdf()).andExpect(status().isBadRequest());

        var noNumber = recordData("COMPLETED", null);
        createRecord(user, noNumber, pdf()).andExpect(status().isBadRequest());

        var future = recordData("COMPLETED", "C-3");
        future.put("issueDate", LocalDate.now(clock).plusDays(1).toString());
        createRecord(user, future, pdf()).andExpect(status().isBadRequest());

        var backwards = recordData("COMPLETED", "C-4");
        backwards.put("expiryDate", LocalDate.now(clock).minusYears(1).toString());
        createRecord(user, backwards, pdf()).andExpect(status().isBadRequest());

        var unknownModule = recordData("IN_PROGRESS", null);
        unknownModule.put("moduleId", 999_999);
        createRecord(user, unknownModule, null).andExpect(status().isBadRequest());

        createRecord(user, Map.of(), null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.moduleId").exists());
        assertEquals(filesBefore, fileCount());
    }

    @Test
    void administratorsCannotApproveTheirOwnRecord() throws Exception {
        String admin = signedIn("ADM-1", Role.ADMIN);
        long id = createdId(createRecord(admin, recordData("COMPLETED", "A-1"), pdf()));
        post_("/api/training-records/" + id + "/review", admin, decision(id, "APPROVED", null))
                .andExpect(status().isForbidden());
    }

    @Test
    void searchFilterSortAndPaginate() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        createdId(createRecord(user, recordData("IN_PROGRESS", null), null));
        // One unfinished record per module, so the others use further modules.
        long expiring = createdId(createRecord(user, forModule("Data Privacy Compliance", "OLD-1"), pdf()));
        createdId(createRecord(user, forModule("RTI Act Compliance", "NEW_1"), pdf()));
        post_("/api/training-records/" + expiring + "/review", admin, decision(expiring, "APPROVED", null))
                .andExpect(status().isOk());
        jdbc.update("update training_record set issue_date = current_date - 10, "
                + "expiry_date = current_date - 1 where record_id = ?", expiring);

        get_("/api/training-records?status=EXPIRED", admin).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/training-records?status=COMPLETED", admin).andExpect(jsonPath("$.totalElements").value(0));
        get_("/api/training-records?status=UNDER_REVIEW", admin).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/training-records?status=IN_PROGRESS", admin).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/training-records?q=cyber", admin).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/training-records?q=compliance", admin).andExpect(jsonPath("$.totalElements").value(2));
        // "_" and "%" are ordinary characters, not wildcards.
        get_("/api/training-records?q=_", admin).andExpect(jsonPath("$.totalElements").value(1));
        get_("/api/training-records?q=%25", admin).andExpect(jsonPath("$.totalElements").value(0));
        get_("/api/training-records?size=2&page=1&sort=employee&direction=asc", admin)
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
        for (String sort : new String[]{"module", "status", "issueDate", "createdAt"}) {
            get_("/api/training-records?sort=" + sort, admin).andExpect(status().isOk());
        }
        get_("/api/training-records?sort=employee.passwordHash", admin).andExpect(status().isBadRequest());
        get_("/api/training-records?status=NOPE", admin).andExpect(status().isBadRequest());
        get_("/api/training-records?size=100000", admin).andExpect(jsonPath("$.size").value(100));

        get_("/api/dashboard", admin)
                .andExpect(jsonPath("$.totalRecords").value(3))
                .andExpect(jsonPath("$.byStatus.EXPIRED").value(1))
                .andExpect(jsonPath("$.byStatus.UNDER_REVIEW").value(1))
                .andExpect(jsonPath("$.monthlySubmissions.length()").value(6))
                .andExpect(jsonPath("$.monthlySubmissions[5].total").value(3))
                .andExpect(jsonPath("$.activeEmployees").value(2));
    }

    @Test
    void catalogItemsInUseAreProtectedAndNamesAreUnique() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        createdId(createRecord(user, recordData("IN_PROGRESS", null), null));

        mvc.perform(delete("/api/training-modules/" + moduleId).header("Authorization", admin))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/instructors/" + instructorId).header("Authorization", admin))
                .andExpect(status().isConflict());
        Long usedDepartment = employees.findById("E-1").orElseThrow().getDepartment().getId();
        mvc.perform(delete("/api/departments/" + usedDepartment).header("Authorization", admin))
                .andExpect(status().isConflict());
        post_("/api/departments", admin, Map.of("name", "finance department")).andExpect(status().isConflict());

        String created = post_("/api/training-types", admin, Map.of("name", "Temporary"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Number typeId = com.jayway.jsonpath.JsonPath.read(created, "$.id");
        mvc.perform(delete("/api/training-types/" + typeId).header("Authorization", admin))
                .andExpect(status().isNoContent());

        mvc.perform(jsonRequest(put("/api/instructors/" + instructorId).header("Authorization", admin),
                Map.of("name", "Test Instructor", "active", false))).andExpect(status().isOk());
        createRecord(user, recordData("IN_PROGRESS", null), null).andExpect(status().isBadRequest());
    }

    @Test
    void onlyOneUnfinishedRecordPerModule() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        long first = createdId(createRecord(user, recordData("IN_PROGRESS", null), null));
        createRecord(user, recordData("IN_PROGRESS", null), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("unfinished")));
        submit(user, first, "ONE-1").andExpect(status().isOk());
        createRecord(user, recordData("IN_PROGRESS", null), null).andExpect(status().isConflict());
        // Another module, and another person, are unaffected.
        long elsewhere = createdId(createRecord(user, forModule("RTI Act Compliance", "ONE-2"), pdf()));
        createdId(createRecord(admin, recordData("IN_PROGRESS", null), null));
        // Moving a record onto an occupied module is refused too.
        post_("/api/training-records/" + elsewhere + "/review", admin, decision(elsewhere, "INVALID", "No"));
        mvc.perform(jsonRequest(put("/api/training-records/" + elsewhere).header("Authorization", user),
                        Map.of("moduleId", moduleId, "instructorId", instructorId,
                                "certificateNumber", "ONE-2", "issueDate", "2025-01-01")))
                .andExpect(status().isConflict());
        // Once approved, the course may be repeated.
        post_("/api/training-records/" + first + "/review", admin, decision(first, "APPROVED", null))
                .andExpect(status().isOk());
        long repeat = createdId(createRecord(user, recordData("IN_PROGRESS", null), null));
        // An officer can still withdraw an approval while a repeat is open...
        post_("/api/training-records/" + first + "/review", admin, decision(first, "INVALID", "Forged"))
                .andExpect(status().isOk());
        // ...but only one of the two can then be waiting for review.
        submit(user, first, "ONE-3").andExpect(status().isConflict());
        mvc.perform(delete("/api/training-records/" + repeat).header("Authorization", user))
                .andExpect(status().isNoContent());
        submit(user, first, "ONE-3").andExpect(status().isOk());
    }

    @Test
    void approvedRecordsCannotBeDeleted() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        long id = createdId(createRecord(user, recordData("COMPLETED", "KEEP-1"), pdf()));
        post_("/api/training-records/" + id + "/review", admin, decision(id, "APPROVED", null));
        mvc.perform(delete("/api/training-records/" + id).header("Authorization", user))
                .andExpect(status().isConflict());
        assertTrue(Files.exists(UPLOADS.resolve(storedPath(id))));
    }

    @Test
    void aDecisionAppliesOnlyToWhatTheOfficerSaw() throws Exception {
        String user = signedIn("E-1", Role.USER);
        String admin = signedIn("ADM-1", Role.ADMIN);
        long id = createdId(createRecord(user, recordData("COMPLETED", "SEEN-1"), pdf()));
        post_("/api/training-records/" + id + "/review", admin, decision(id, "INVALID", "Blurry"))
                .andExpect(status().isOk());
        Map<String, Object> onScreen = decision(id, "APPROVED", null);

        // The employee replaces the certificate while the officer still has the old one open.
        submit(user, id, "SWAPPED-1").andExpect(status().isOk());

        post_("/api/training-records/" + id + "/review", admin, onScreen)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("changed")));
        get_("/api/training-records/" + id, admin).andExpect(jsonPath("$.displayStatus").value("UNDER_REVIEW"));
        post_("/api/training-records/" + id + "/review", admin, decision(id, "APPROVED", null))
                .andExpect(status().isOk());
        post_("/api/training-records/" + id + "/review", admin, Map.of("decision", "APPROVED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.version").exists());
    }

    @Test
    void todayIsDecidedByTheConfiguredZoneNotTheServers() throws Exception {
        ZoneId india = ZoneId.of("Asia/Kolkata");
        assertEquals(india, clock.getZone());
        String user = signedIn("E-1", Role.USER);
        var data = recordData("COMPLETED", "TODAY-1");
        data.put("issueDate", LocalDate.now(india).toString());
        createRecord(user, data, pdf()).andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions submit(String token, long id, String number)
            throws Exception {
        return mvc.perform(multipart("/api/training-records/" + id + "/certificate")
                .file(dataPart(Map.of("certificateNumber", number,
                        "issueDate", LocalDate.now(clock).toString())))
                .file(pdf()).header("Authorization", token));
    }

    private Map<String, Object> forModule(String module, String certificateNumber) {
        var data = recordData("COMPLETED", certificateNumber);
        data.put("moduleId", modules.findByNameIgnoreCase(module).orElseThrow().getId());
        return data;
    }

    private String storedPath(long id) {
        return jdbc.queryForObject("select file_path from training_record where record_id = ?", String.class, id);
    }

    private long fileCount() throws IOException {
        try (Stream<Path> files = Files.list(UPLOADS)) {
            return files.count();
        }
    }
}
