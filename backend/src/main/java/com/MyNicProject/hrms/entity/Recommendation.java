package com.MyNicProject.hrms.entity;

import com.MyNicProject.hrms.learning.Readiness;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** One course suggested in a run. */
@Entity
@Table(name = "recommendation")
@Getter
@Setter
public class Recommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "recommendation_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private RecommendationRun run;

    @Column(name = "module_id", nullable = false)
    private Long moduleId;

    @Column(name = "module_name", nullable = false)
    private String moduleName;

    @Column(name = "rank_no", nullable = false)
    private int rankNo;

    @Column(name = "score", nullable = false)
    private double score;

    @Column(name = "points_closed", nullable = false)
    private int pointsClosed;

    @Enumerated(EnumType.STRING)
    @Column(name = "readiness", nullable = false, length = 30)
    private Readiness readiness;

    @Column(name = "assigned", nullable = false)
    private boolean assigned;

    /** Names of courses advised first, one per line. */
    @Column(name = "requires_first", length = 3000)
    private String requiresFirst;

    @Column(name = "rule_explanation", nullable = false, length = 2000)
    private String ruleExplanation;

    @Column(name = "ai_explanation", length = 2000)
    private String aiExplanation;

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

    @ElementCollection
    @CollectionTable(name = "recommendation_skill", joinColumns = @JoinColumn(name = "recommendation_id"))
    @OrderColumn(name = "position")
    private List<ClosedSkill> skills = new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
