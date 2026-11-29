package com.MyNicProject.hrms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** One gap as it was when recommendations were generated. */
@Embeddable
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RunGap {

    @Column(name = "skill_id", nullable = false)
    private Long skillId;

    @Column(name = "skill_name", nullable = false, length = 100)
    private String skillName;

    @Column(name = "required_level", nullable = false)
    private int requiredLevel;

    @Column(name = "current_level", nullable = false)
    private int currentLevel;

    @Column(name = "importance", nullable = false)
    private int importance;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence", nullable = false, length = 20)
    private SkillEvidence evidence;

    /** The highest level an offered course taught, or null if none did. */
    @Column(name = "best_course_level")
    private Integer bestCourseLevel;
}
