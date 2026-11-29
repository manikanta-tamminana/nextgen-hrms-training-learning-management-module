package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.SkillEvidence;

import java.util.List;

/** One person's required skills compared with what they can currently show. */
public record SkillGapResponse(String employeeId, String name, String department, String jobRole,
                               Summary summary, List<Gap> skills) {

    /**
     * @param score          weighted share of requirements not met, 0 to 100; null when nothing is required
     * @param coverage       share of required skills with a verified level or approved training, 0 to 100;
     *                       null when nothing is required
     * @param assessedSkills required skills that have either of those
     * @param explanation    the score written out in words
     */
    public record Summary(Double score, Double coverage, int requiredSkills, int skillsBelow, int assessedSkills,
                          int gapPoints, int maximumPoints, String explanation) {
    }

    /**
     * @param currentLevel the higher of the verified and training levels, 0 if neither
     * @param gap          levels still missing; never negative
     * @param gapPoints    gap multiplied by importance
     */
    public record Gap(Long skillId, String skill, String category, int requiredLevel, int currentLevel, int gap,
                      int importance, int gapPoints, int maximumPoints, SkillEvidence evidence,
                      Integer selfLevel, Integer verifiedLevel, Integer trainingLevel, String trainingModule,
                      String explanation) {
    }
}
