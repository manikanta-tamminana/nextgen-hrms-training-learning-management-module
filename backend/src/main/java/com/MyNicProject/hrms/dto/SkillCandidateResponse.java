package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.SkillEvidence;

/** One person who needs a skill, and where they stand. */
public record SkillCandidateResponse(String employeeId, String name, String department, String jobRole,
                                     int requiredLevel, int currentLevel, int gap, int importance, int gapPoints,
                                     SkillEvidence evidence) {
}
