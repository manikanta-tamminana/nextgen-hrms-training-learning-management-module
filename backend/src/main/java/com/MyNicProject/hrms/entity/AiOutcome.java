package com.MyNicProject.hrms.entity;

public enum AiOutcome {
    /** The answer was used. */
    SUCCESS,
    /** The request failed or timed out. */
    FAILED,
    /** An answer arrived but did not pass the grounding checks, so it was not shown. */
    REJECTED,
    /** The model could not answer, so the built-in rules did. */
    FALLBACK
}
