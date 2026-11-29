package com.MyNicProject.hrms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A required skill: where the person started and where the plan would take them. */
@Embeddable
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoadmapTarget {

    @Column(name = "skill_id", nullable = false)
    private Long skillId;

    @Column(name = "skill_name", nullable = false, length = 100)
    private String skillName;

    @Column(name = "current_level", nullable = false)
    private int currentLevel;

    @Column(name = "required_level", nullable = false)
    private int requiredLevel;

    @Column(name = "projected_level", nullable = false)
    private int projectedLevel;

    @Column(name = "importance", nullable = false)
    private int importance;
}
