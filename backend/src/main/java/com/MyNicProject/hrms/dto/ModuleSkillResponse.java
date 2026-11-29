package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.ModuleSkill;

public record ModuleSkillResponse(Long skillId, String skill, int level) {

    public static ModuleSkillResponse from(ModuleSkill link) {
        return new ModuleSkillResponse(link.getSkill().getId(), link.getSkill().getName(), link.getLevelTaught());
    }
}
