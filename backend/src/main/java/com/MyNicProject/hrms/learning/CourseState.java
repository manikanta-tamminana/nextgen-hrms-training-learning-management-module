package com.MyNicProject.hrms.learning;

/** Where one person stands with one course, judged from their training records. */
public enum CourseState {
    /** An approved certificate that has not expired. */
    COMPLETED,
    UNDER_REVIEW,
    IN_PROGRESS,
    CORRECTION_NEEDED,
    /** No record counts: never taken, or the certificate expired. */
    NONE
}
