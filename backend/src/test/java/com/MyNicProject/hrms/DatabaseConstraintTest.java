package com.MyNicProject.hrms;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.*;

/** Rules the database holds even if the application were bypassed. */
class DatabaseConstraintTest extends IntegrationTest {

    @BeforeEach
    void person() {
        employee("E-1", Role.USER, AccountStatus.ACTIVE);
    }

    @Test
    void refusesImpossibleRecords() {
        insert("C-1", "COMPLETED", "APPROVED", "2026-01-10", "2026-02-10");
        // Certificate numbers differ by more than capitals.
        assertRefused(() -> insert("c-1", "COMPLETED", "WAITING", "2026-01-10", null));
        assertRefused(() -> insert("C-2", "COMPLETED", "WAITING", "2026-01-10", "2026-01-09"));
        assertRefused(() -> insert("C-3", "COMPLETED", "WAITING", null, "2026-01-09"));
        assertRefused(() -> insert("C-4", "IN_PROGRESS", "APPROVED", null, null));
        assertRefused(() -> insert("C-5", "DONE", "WAITING", null, null));
        assertRefused(() -> insert("C-6", "COMPLETED", "MAYBE", null, null));
    }

    @Test
    void refusesOrphansAndUnknownValues() {
        assertRefused(() -> jdbc.update("insert into training_record (employee_id, module_id, status) "
                + "values ('NOBODY', ?, 'IN_PROGRESS')", moduleId));
        assertRefused(() -> jdbc.update("update employee set role = 'ROOT'"));
        assertRefused(() -> jdbc.update("update employee set account_status = 'GHOST'"));
        assertRefused(() -> jdbc.update("insert into ai_call (created_at, employee_id, feature, provider, outcome) "
                + "values (now(), 'E-1', 'OTHER', 'x', 'SUCCESS')"));
        assertRefused(() -> jdbc.update("insert into workforce_insight (generated_by, created_at, ai_status, "
                + "text_source) values ('E-1', now(), 'READY', 'GUESS')"));
        assertRefused(() -> jdbc.update("delete from training_type"));
    }

    private void insert(String certificate, String status, String approval, String issued, String expires) {
        jdbc.update("""
                insert into training_record (employee_id, module_id, status, approval_status, certificate_number,
                                             issue_date, expiry_date, uploaded_at)
                values ('E-1', ?, ?, ?, ?, cast(? as date), cast(? as date), now())
                """, moduleId, status, approval, certificate, issued, expires);
    }

    private static void assertRefused(Runnable change) {
        assertThrows(DataIntegrityViolationException.class, change::run);
    }
}
