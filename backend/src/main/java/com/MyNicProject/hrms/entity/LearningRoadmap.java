package com.MyNicProject.hrms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** An ordered learning plan, as it was when generated. */
@Entity
@Table(name = "learning_roadmap")
@Getter
@Setter
public class LearningRoadmap {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "roadmap_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "generated_by", nullable = false)
    private Employee generatedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "superseded_at")
    private LocalDateTime supersededAt;

    @Column(name = "formula_version", nullable = false, length = 30)
    private String formulaVersion;

    @Column(name = "job_role_name", length = 100)
    private String jobRoleName;

    @Column(name = "start_score")
    private Double startScore;

    @Column(name = "projected_score")
    private Double projectedScore;

    @Column(name = "overview", nullable = false, length = 2000)
    private String overview;

    @Column(name = "ai_overview", length = 2000)
    private String aiOverview;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReviewStatus status = ReviewStatus.PROPOSED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private Employee reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    @Embedded
    private AiNarrative ai = new AiNarrative();

    @ElementCollection
    @CollectionTable(name = "roadmap_target", joinColumns = @JoinColumn(name = "roadmap_id"))
    @OrderColumn(name = "position")
    private List<RoadmapTarget> targets = new ArrayList<>();

    @OneToMany(mappedBy = "roadmap", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stepNo")
    private List<RoadmapStep> steps = new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
