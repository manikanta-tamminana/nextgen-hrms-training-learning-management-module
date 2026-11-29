package com.MyNicProject.hrms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "skill_requirement")
@Getter
@Setter
public class SkillRequirement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "requirement_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id", nullable = false)
    private Skill skill;

    /** Null means "any department". */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    /** Null means "any job role". */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_role_id")
    private JobRole jobRole;

    @Column(name = "required_level", nullable = false)
    private int requiredLevel;

    /** 1 useful, 2 important, 3 essential. */
    @Column(name = "importance", nullable = false)
    private int importance = 2;

    /** Whether this applies to someone in that department with that job role; either may be null. */
    public boolean appliesTo(Long departmentId, Long jobRoleId) {
        return (department == null || department.getId().equals(departmentId))
                && (jobRole == null || jobRole.getId().equals(jobRoleId));
    }
}
