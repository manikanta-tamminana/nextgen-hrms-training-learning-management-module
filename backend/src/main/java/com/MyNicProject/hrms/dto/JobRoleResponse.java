package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.JobRole;

public record JobRoleResponse(Long id, String name, String description, boolean active) {

    public static JobRoleResponse from(JobRole role) {
        return new JobRoleResponse(role.getId(), role.getName(), role.getDescription(), role.isActive());
    }
}
