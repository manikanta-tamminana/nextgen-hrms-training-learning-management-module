package com.MyNicProject.hrms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.Setter;

/** The state of the model-written part of a saved result. */
@Embeddable
@Getter
@Setter
public class AiNarrative {

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_status", nullable = false, length = 20)
    private AiStatus status = AiStatus.NOT_REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "text_source", nullable = false, length = 10)
    private TextSource source = TextSource.RULES;

    @Column(name = "ai_model", length = 100)
    private String model;

    @Column(name = "prompt_version", length = 50)
    private String promptVersion;

    /** A short, safe explanation when there is no model text. */
    @Column(name = "ai_note", length = 300)
    private String note;
}
