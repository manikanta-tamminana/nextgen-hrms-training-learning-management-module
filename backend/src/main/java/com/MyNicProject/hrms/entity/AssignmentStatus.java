package com.MyNicProject.hrms.entity;

/** Where an assigned course stands. Calculated from records, never stored. */
public enum AssignmentStatus {
    COMPLETED,
    UNDER_REVIEW,
    OVERDUE,
    CORRECTION_NEEDED,
    IN_PROGRESS,
    NOT_STARTED
}
