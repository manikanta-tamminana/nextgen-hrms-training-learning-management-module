package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.EmployeeSkill;
import com.MyNicProject.hrms.entity.Role;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Permission rules checked against mocked repositories. */
@ExtendWith(MockitoExtension.class)
class EmployeeSkillServiceTest {

    @Mock
    private EmployeeRepository employees;
    @Mock
    private SkillRepository skills;
    @Mock
    private SkillRequirementRepository requirements;
    @Mock
    private EmployeeSkillRepository ratings;
    @Mock
    private ModuleSkillRepository moduleSkills;
    @Mock
    private AuditService audit;

    private EmployeeSkillService service;

    private final CurrentUser officer = new CurrentUser("ADM-1", "Officer", Role.ADMIN);
    private final CurrentUser employee = new CurrentUser("E-1", "Employee", Role.USER);

    @BeforeEach
    void create() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-15T10:00:00Z"), ZoneOffset.UTC);
        service = new EmployeeSkillService(employees, skills, requirements, ratings, moduleSkills, audit, clock);
    }

    @Test
    void refusalsHappenBeforeAnythingIsRead() {
        assertRefused(HttpStatus.FORBIDDEN, () -> service.verify(employee, "E-2", 1L, 3));
        assertRefused(HttpStatus.FORBIDDEN, () -> service.verify(officer, "ADM-1", 1L, 3));
        assertRefused(HttpStatus.NOT_FOUND, () -> service.profile(employee, "E-2"));
        verifyNoInteractions(employees, skills, ratings);
    }

    @Test
    void verifyingRecordsWhoAndWhen() {
        Employee target = person("E-1");
        Employee reviewer = person("ADM-1");
        when(employees.findWithDepartment("E-1")).thenReturn(Optional.of(target));
        when(employees.getReferenceById("ADM-1")).thenReturn(reviewer);
        when(skills.findById(1L)).thenReturn(Optional.of(SkillProfileCalculatorTest.skill(1, "Security")));
        when(ratings.findByEmployeeEmployeeIdAndSkillId("E-1", 1L)).thenReturn(Optional.empty());

        service.verify(officer, "E-1", 1L, 3);

        ArgumentCaptor<EmployeeSkill> saved = ArgumentCaptor.forClass(EmployeeSkill.class);
        verify(ratings).save(saved.capture());
        assertEquals(3, saved.getValue().getVerifiedLevel());
        assertSame(reviewer, saved.getValue().getVerifiedBy());
        assertEquals("2026-01-15T10:00", saved.getValue().getVerifiedAt().toString());
        assertNull(saved.getValue().getSelfLevel());
    }

    @Test
    void clearingARatingThatDoesNotExistSavesNothing() {
        when(employees.findWithDepartment("E-1")).thenReturn(Optional.of(person("E-1")));
        when(skills.findById(1L)).thenReturn(Optional.of(SkillProfileCalculatorTest.skill(1, "Security")));
        when(ratings.findByEmployeeEmployeeIdAndSkillId("E-1", 1L)).thenReturn(Optional.empty());

        service.rateSelf(employee, "E-1", 1L, null);

        verify(ratings, never()).save(any());
        verify(ratings, never()).delete(any());
    }

    private static Employee person(String id) {
        Employee person = new Employee();
        person.setEmployeeId(id);
        person.setName(id);
        return person;
    }

    private static void assertRefused(HttpStatus expected, Runnable action) {
        assertEquals(expected, assertThrows(ApiException.class, action::run).getStatus());
    }
}
