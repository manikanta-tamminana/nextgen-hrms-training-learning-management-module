package com.MyNicProject.hrms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** A saved insight: the figures as they were, and what was concluded from them. */
@Entity
@Table(name = "workforce_insight")
@Getter
@Setter
public class WorkforceInsight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "insight_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "generated_by", nullable = false)
    private Employee generatedBy;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Embedded
    private AiNarrative ai = new AiNarrative();

    @ElementCollection
    @CollectionTable(name = "workforce_insight_fact", joinColumns = @JoinColumn(name = "insight_id"))
    @OrderColumn(name = "position")
    private List<InsightFact> facts = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "workforce_insight_finding", joinColumns = @JoinColumn(name = "insight_id"))
    @OrderColumn(name = "position")
    private List<InsightFinding> findings = new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
