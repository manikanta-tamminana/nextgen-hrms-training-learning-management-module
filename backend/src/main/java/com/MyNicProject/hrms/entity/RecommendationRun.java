package com.MyNicProject.hrms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** One generated set of recommendations, with the gaps it was based on. */
@Entity
@Table(name = "recommendation_run")
@Getter
@Setter
public class RecommendationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "run_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "generated_by", nullable = false)
    private Employee generatedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** Set when a newer run replaced this one. */
    @Column(name = "superseded_at")
    private LocalDateTime supersededAt;

    @Column(name = "formula_version", nullable = false, length = 30)
    private String formulaVersion;

    @Column(name = "job_role_name", length = 100)
    private String jobRoleName;

    @Column(name = "gap_score")
    private Double gapScore;

    @Column(name = "coverage")
    private Double coverage;

    @Column(name = "gap_points", nullable = false)
    private int gapPoints;

    @Column(name = "maximum_points", nullable = false)
    private int maximumPoints;

    @Column(name = "summary", nullable = false, length = 2000)
    private String summary;

    @Column(name = "ai_summary", length = 2000)
    private String aiSummary;

    @Embedded
    private AiNarrative ai = new AiNarrative();

    @ElementCollection
    @CollectionTable(name = "recommendation_run_gap", joinColumns = @JoinColumn(name = "run_id"))
    @OrderColumn(name = "position")
    private List<RunGap> gaps = new ArrayList<>();

    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("rankNo")
    private List<Recommendation> recommendations = new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
