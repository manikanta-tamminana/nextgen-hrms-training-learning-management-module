package com.MyNicProject.hrms.entity;

/** Whether AI-written text has been added to a result. */
public enum AiStatus {
    NOT_REQUESTED,
    PENDING,
    READY,
    /** It was tried and did not work; the rule-written text stands. */
    FAILED,
    /** No model is configured, or a usage limit is reached. */
    UNAVAILABLE
}
