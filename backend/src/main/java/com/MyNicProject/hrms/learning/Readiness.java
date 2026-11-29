package com.MyNicProject.hrms.learning;

/** Whether a suggested course can usefully be started now. */
public enum Readiness {
    READY,
    IN_PROGRESS,
    CORRECTION_NEEDED,
    /** Another course is advised first. This is advice and does not block enrollment. */
    NEEDS_PREREQUISITES,
    /** The certificate is waiting for a reporting officer; there is nothing to do yet. */
    UNDER_REVIEW,
    /** A course advised first is no longer offered. */
    PREREQUISITE_UNAVAILABLE
}
