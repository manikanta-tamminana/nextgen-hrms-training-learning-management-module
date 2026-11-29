package com.MyNicProject.hrms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "roadmap_step")
@Getter
@Setter
public class RoadmapStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "step_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roadmap_id", nullable = false)
    private LearningRoadmap roadmap;

    @Column(name = "step_no", nullable = false)
    private int stepNo;

    @Column(name = "module_id", nullable = false)
    private Long moduleId;

    @Column(name = "module_name", nullable = false)
    private String moduleName;

    @Column(name = "requires_first", length = 3000)
    private String requiresFirst;

    @Column(name = "prerequisite_only", nullable = false)
    private boolean prerequisiteOnly;

    @Column(name = "score_after")
    private Double scoreAfter;

    @Column(name = "milestone", nullable = false, length = 2000)
    private String milestone;

    @Column(name = "outcome", nullable = false, length = 2000)
    private String outcome;

    @Column(name = "ai_guidance", length = 2000)
    private String aiGuidance;

    @ElementCollection
    @CollectionTable(name = "roadmap_step_skill", joinColumns = @JoinColumn(name = "step_id"))
    @OrderColumn(name = "position")
    private List<ClosedSkill> skills = new ArrayList<>();
}
