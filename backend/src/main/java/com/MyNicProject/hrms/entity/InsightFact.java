package com.MyNicProject.hrms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A calculated figure, written as a sentence. */
@Embeddable
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InsightFact {

    @Column(name = "fact_id", nullable = false, length = 60)
    private String factId;

    @Column(name = "statement", nullable = false, length = 500)
    private String statement;
}
