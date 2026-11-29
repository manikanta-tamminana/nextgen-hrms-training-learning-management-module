package com.MyNicProject.hrms.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** An interpretation and a suggested action, resting on one or more facts. */
@Embeddable
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InsightFinding {

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "interpretation", nullable = false, length = 1500)
    private String interpretation;

    @Column(name = "suggested_action", nullable = false, length = 1000)
    private String suggestedAction;

    /** Comma-separated fact identifiers. */
    @Column(name = "fact_ids", nullable = false, length = 500)
    private String factIds;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private TextSource source;
}
