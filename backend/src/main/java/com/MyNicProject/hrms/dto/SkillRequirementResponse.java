package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.SkillRequirement;

public record SkillRequirementResponse(Long id, Long skillId, String skill, Long departmentId, String department,
                                       Long jobRoleId, String jobRole, int requiredLevel, int importance) {

    public static SkillRequirementResponse from(SkillRequirement requirement) {
        var department = requirement.getDepartment();
        var jobRole = requirement.getJobRole();
        return new SkillRequirementResponse(requirement.getId(),
                requirement.getSkill().getId(), requirement.getSkill().getName(),
                department == null ? null : department.getId(),
                department == null ? null : department.getName(),
                jobRole == null ? null : jobRole.getId(),
                jobRole == null ? null : jobRole.getName(),
                requirement.getRequiredLevel(), requirement.getImportance());
    }
}
