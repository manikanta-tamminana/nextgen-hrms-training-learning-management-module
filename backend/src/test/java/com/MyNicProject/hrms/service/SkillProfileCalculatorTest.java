package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.SkillProfileResponse.Line;
import com.MyNicProject.hrms.entity.EmployeeSkill;
import com.MyNicProject.hrms.entity.Skill;
import com.MyNicProject.hrms.entity.SkillRequirement;
import com.MyNicProject.hrms.repository.TrainingEvidence;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The combining rules on their own: no Spring, no database. */
class SkillProfileCalculatorTest {

    @Test
    void takesTheHighestOfEachSource() {
        Skill security = skill(1, "Security");
        Line line = only(SkillProfileCalculator.combine(
                List.of(requirement(security, 2, 3), requirement(security, 4, 1)),
                List.of(rating(security, 5, 2)),
                List.of(new TrainingEvidence(1L, "Security", null, 3, "Basic course"),
                        new TrainingEvidence(1L, "Security", null, 1, "Intro"))));

        assertEquals(4, line.requiredLevel());
        assertEquals(3, line.importance());
        assertEquals(5, line.selfLevel());
        assertEquals(3, line.trainingLevel());
        assertEquals("Basic course", line.trainingModule());
        // 3 from training beats 2 verified; the self-rating of 5 is ignored.
        assertEquals(3, line.currentLevel());
    }

    @Test
    void listsRequiredSkillsFirstByImportanceThenName() {
        Skill minor = skill(1, "Aaa");
        Skill essential = skill(2, "Zzz");
        Skill extra = skill(3, "Extra");
        List<Line> lines = SkillProfileCalculator.combine(
                List.of(requirement(minor, 1, 1), requirement(essential, 1, 3)),
                List.of(rating(extra, 1, null)), List.of());

        assertEquals(List.of("Zzz", "Aaa", "Extra"), lines.stream().map(Line::skill).toList());
        assertNull(lines.get(2).requiredLevel());
        assertEquals(0, lines.get(2).currentLevel());
    }

    @Test
    void isEmptyWhenThereIsNothingToCombine() {
        assertTrue(SkillProfileCalculator.combine(List.of(), List.of(), List.of()).isEmpty());
    }

    private static Line only(List<Line> lines) {
        assertEquals(1, lines.size());
        return lines.get(0);
    }

    static Skill skill(long id, String name) {
        Skill skill = new Skill();
        skill.setId(id);
        skill.setName(name);
        return skill;
    }

    private static SkillRequirement requirement(Skill skill, int level, int importance) {
        SkillRequirement requirement = new SkillRequirement();
        requirement.setSkill(skill);
        requirement.setRequiredLevel(level);
        requirement.setImportance(importance);
        return requirement;
    }

    private static EmployeeSkill rating(Skill skill, Integer self, Integer verified) {
        EmployeeSkill rating = new EmployeeSkill();
        rating.setSkill(skill);
        rating.setSelfLevel(self);
        rating.setVerifiedLevel(verified);
        return rating;
    }
}
