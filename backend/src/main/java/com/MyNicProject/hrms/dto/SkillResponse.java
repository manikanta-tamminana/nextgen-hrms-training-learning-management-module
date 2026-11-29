package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.Skill;

public record SkillResponse(Long id, String name, String category, String description, boolean active) {

    public static SkillResponse from(Skill skill) {
        return new SkillResponse(skill.getId(), skill.getName(), skill.getCategory(),
                skill.getDescription(), skill.isActive());
    }
}
