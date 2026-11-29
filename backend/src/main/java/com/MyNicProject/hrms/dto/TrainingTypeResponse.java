package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.TrainingType;

public record TrainingTypeResponse(Long id, String name, String description, boolean active) {

    public static TrainingTypeResponse from(TrainingType type) {
        return new TrainingTypeResponse(type.getId(), type.getName(), type.getDescription(), type.isActive());
    }
}
