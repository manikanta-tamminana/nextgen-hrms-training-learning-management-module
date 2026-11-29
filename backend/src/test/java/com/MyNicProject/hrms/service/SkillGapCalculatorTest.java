package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.OrganisationGapResponse;
import com.MyNicProject.hrms.dto.SkillGapResponse.Gap;
import com.MyNicProject.hrms.dto.SkillProfileResponse.Line;
import com.MyNicProject.hrms.entity.SkillEvidence;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** The gap arithmetic on its own: no Spring, no database. Expected values are worked out by hand. */
class SkillGapCalculatorTest {

    @Test
    void worksOutTheDocumentedExample() {
        var result = SkillGapCalculator.assess(List.of(
                line(1, "Financial Rules", 4, 3, null, 2, null),
                line(2, "Public Procurement", 3, 2, null, 3, null),
                line(3, "Cyber Security", 2, 2, null, null, null)));

        // (2x3 + 0x2 + 2x2) / (4x3 + 3x2 + 2x2) = 10 / 22
        assertEquals(10, result.summary().gapPoints());
        assertEquals(22, result.summary().maximumPoints());
        assertEquals(45.5, result.summary().score());
        assertEquals(2, result.summary().skillsBelow());
        assertEquals(2, result.summary().assessedSkills());
        assertEquals(66.7, result.summary().coverage());
        assertTrue(result.summary().explanation().startsWith("10 of 22 weighted points are missing (45.5%)"));
        assertEquals(List.of("Financial Rules", "Cyber Security", "Public Procurement"),
                result.skills().stream().map(Gap::skill).toList());
        assertEquals("Needs level 4, current is verified level 2. Gap 2 x importance 3 = 6 of 12 points.",
                result.skills().get(0).explanation());
    }

    @Test
    void aSurplusNeverOffsetsAGap() {
        var result = SkillGapCalculator.assess(List.of(
                line(1, "Surplus", 1, 2, null, 5, null),
                line(2, "Missing", 4, 2, null, null, null)));

        Gap surplus = result.skills().get(1);
        assertEquals(0, surplus.gap());
        assertEquals(0, surplus.gapPoints());
        assertEquals(80.0, result.summary().score());
    }

    @Test
    void saysWhatEachLevelRestsOn() {
        var skills = SkillGapCalculator.assess(List.of(
                line(1, "A verified", 3, 1, null, 3, 2),
                line(2, "B equal", 3, 1, null, 2, 2),
                line(3, "C training", 3, 1, null, 1, 2),
                line(4, "D self", 3, 1, 5, null, null),
                line(5, "E nothing", 3, 1, null, null, null))).skills().stream()
                .sorted((a, b) -> a.skill().compareTo(b.skill()))
                .toList();

        assertEquals(List.of(SkillEvidence.VERIFIED, SkillEvidence.VERIFIED, SkillEvidence.TRAINING,
                        SkillEvidence.SELF_ONLY, SkillEvidence.UNASSESSED),
                skills.stream().map(Gap::evidence).toList());
        // A self-rating of 5 closes nothing.
        assertEquals(3, skills.get(3).gap());
    }

    @Test
    void hasNoScoreWhenNothingIsRequired() {
        var result = SkillGapCalculator.assess(List.of(line(1, "Extra", null, null, 4, 4, null)));

        assertNull(result.summary().score());
        assertNull(result.summary().coverage());
        assertTrue(result.skills().isEmpty());
    }

    @Test
    void averagesPeopleEquallyAndCountsThoseWithoutRequirementsSeparately() {
        // One of 2 points missing nothing, the other all of 15: points would say 88%, people say 50%.
        var met = subject("E-1", 1L, "Finance", line(1, "Rules", 1, 2, null, 1, null));
        var unmet = subject("E-2", 1L, "Finance", line(2, "Security", 5, 3, null, null, null));
        var none = subject("E-3", 1L, "Finance");
        var elsewhere = subject("E-4", null, null);

        OrganisationGapResponse result = SkillGapCalculator.organisation(List.of(met, unmet, none, elsewhere));

        assertEquals(4, result.totals().employees());
        assertEquals(2, result.totals().employeesScored());
        assertEquals(2, result.totals().employeesWithoutRequirements());
        assertEquals(50.0, result.totals().averageScore());
        assertEquals(50.0, result.totals().coverage());
        assertEquals("Finance", result.departments().get(0).department());
        assertEquals(50.0, result.departments().get(0).averageScore());
        assertEquals(1, result.departments().get(0).employeesWithoutRequirements());
        assertNull(result.departments().get(1).averageScore(), "a department with no requirements has no score");
        assertEquals(List.of("E-2", "E-1"), result.employees().stream()
                .map(OrganisationGapResponse.Person::employeeId).toList());
        assertEquals("Security", result.skills().get(0).skill());
        assertEquals(15, result.skills().get(0).gapPoints());
        assertEquals(1, result.skills().get(0).employeesUnassessed());
        assertEquals(0.0, result.skills().get(0).coverage());
    }

    @Test
    void givesTheSameResultInAnyOrder() {
        List<SkillGapCalculator.Subject> subjects = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            subjects.add(subject("E-" + i, (long) (i % 3), "Dept " + (i % 3),
                    line(1 + i % 5, "Skill " + (i % 5), 1 + i % 5, 1 + i % 3, null, i % 4 == 0 ? null : i % 4, null),
                    line(10, "Shared", 3, 2, null, i % 6 == 0 ? null : 1 + i % 3, null)));
        }
        var expected = SkillGapCalculator.organisation(subjects);
        Collections.shuffle(subjects, new Random(7));

        assertEquals(expected, SkillGapCalculator.organisation(subjects));
    }

    private static SkillGapCalculator.Subject subject(String id, Long departmentId, String department,
                                                      Line... lines) {
        return new SkillGapCalculator.Subject(id, "Name " + id, departmentId, department, null,
                SkillGapCalculator.assess(List.of(lines)));
    }

    private static Line line(long id, String skill, Integer required, Integer importance, Integer self,
                             Integer verified, Integer training) {
        int current = Math.max(verified == null ? 0 : verified, training == null ? 0 : training);
        return new Line(id, skill, null, required, importance, self, verified, null, training,
                training == null ? null : "Course", current);
    }
}
