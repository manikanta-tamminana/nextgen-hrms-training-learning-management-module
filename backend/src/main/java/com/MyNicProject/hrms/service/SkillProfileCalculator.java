package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.SkillProfileResponse.Line;
import com.MyNicProject.hrms.entity.EmployeeSkill;
import com.MyNicProject.hrms.entity.Skill;
import com.MyNicProject.hrms.entity.SkillRequirement;
import com.MyNicProject.hrms.repository.TrainingEvidence;

import java.util.*;

/**
 * Combines requirements, ratings and training into one line per skill. It is
 * plain Java with no database or network, so the rules can be tested exactly.
 *
 * <ul>
 *   <li>Overlapping requirements: the highest level and the highest importance apply.</li>
 *   <li>Current level: the higher of the verified level and the best approved, unexpired training.</li>
 *   <li>Self-ratings are displayed and never counted.</li>
 * </ul>
 */
public final class SkillProfileCalculator {

    private SkillProfileCalculator() {
    }

    public static List<Line> combine(List<SkillRequirement> requirements, List<EmployeeSkill> ratings,
                                     List<TrainingEvidence> training) {
        Map<Long, Draft> drafts = new HashMap<>();
        for (SkillRequirement requirement : requirements) {
            Draft draft = draft(drafts, requirement.getSkill());
            draft.required = highest(draft.required, requirement.getRequiredLevel());
            draft.importance = highest(draft.importance, requirement.getImportance());
        }
        for (EmployeeSkill rating : ratings) {
            Draft draft = draft(drafts, rating.getSkill());
            draft.self = rating.getSelfLevel();
            draft.verified = rating.getVerifiedLevel();
            draft.verifiedBy = rating.getVerifiedBy() == null ? null : rating.getVerifiedBy().getName();
        }
        for (TrainingEvidence evidence : training) {
            Draft draft = drafts.computeIfAbsent(evidence.skillId(),
                    id -> new Draft(id, evidence.skill(), evidence.category()));
            if (draft.training == null || evidence.level() > draft.training) {
                draft.training = evidence.level();
                draft.module = evidence.module();
            }
        }
        // Required skills first, the most important at the top.
        return drafts.values().stream()
                .sorted(Comparator.comparing((Draft d) -> d.importance == null ? 0 : d.importance).reversed()
                        .thenComparing(d -> d.skill.toLowerCase(Locale.ROOT)))
                .map(Draft::toLine)
                .toList();
    }

    private static Draft draft(Map<Long, Draft> drafts, Skill skill) {
        return drafts.computeIfAbsent(skill.getId(), id -> new Draft(id, skill.getName(), skill.getCategory()));
    }

    private static Integer highest(Integer current, int candidate) {
        return current == null || candidate > current ? candidate : current;
    }

    private static final class Draft {
        private final Long id;
        private final String skill;
        private final String category;
        private Integer required;
        private Integer importance;
        private Integer self;
        private Integer verified;
        private String verifiedBy;
        private Integer training;
        private String module;

        private Draft(Long id, String skill, String category) {
            this.id = id;
            this.skill = skill;
            this.category = category;
        }

        private Line toLine() {
            int currentLevel = Math.max(verified == null ? 0 : verified, training == null ? 0 : training);
            return new Line(id, skill, category, required, importance, self, verified, verifiedBy,
                    training, module, currentLevel);
        }
    }
}
