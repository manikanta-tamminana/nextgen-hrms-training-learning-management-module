package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.TrainingModule;

/** @param active false when the advised course is no longer offered */
public record PrerequisiteResponse(Long moduleId, String module, boolean active) {

    public static PrerequisiteResponse from(TrainingModule module) {
        return new PrerequisiteResponse(module.getId(), module.getName(), module.isActive());
    }
}
