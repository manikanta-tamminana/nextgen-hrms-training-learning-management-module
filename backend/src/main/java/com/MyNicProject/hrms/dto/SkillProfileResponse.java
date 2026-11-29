package com.MyNicProject.hrms.dto;

import java.util.List;

/**
 * One person's skills: everything required of them, rated, or taught by their approved training.
 */
public record SkillProfileResponse(String employeeId, String name, String department, String jobRole,
                                   List<Line> skills) {

    /**
     * @param requiredLevel null when nothing requires this skill of the person
     * @param currentLevel  the higher of the verified and training levels, 0 if neither.
     *                      The self-rating is shown but deliberately does not count.
     */
    public record Line(Long skillId, String skill, String category, Integer requiredLevel, Integer importance,
                       Integer selfLevel, Integer verifiedLevel, String verifiedBy,
                       Integer trainingLevel, String trainingModule, int currentLevel) {
    }
}
