package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.TrainingModule;

public record TrainingModuleResponse(Long id, String name, String description,
                                     Long typeId, String type, boolean active) {

    public static TrainingModuleResponse from(TrainingModule module) {
        return new TrainingModuleResponse(module.getId(), module.getName(), module.getDescription(),
                module.getType().getId(), module.getType().getName(), module.isActive());
    }
}
