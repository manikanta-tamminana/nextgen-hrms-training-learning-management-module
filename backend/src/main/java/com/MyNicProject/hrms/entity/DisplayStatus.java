package com.MyNicProject.hrms.entity;

import java.time.LocalDate;

/**
 * The single status shown to people. It is derived, never stored, so it can
 * not drift out of sync with the columns it is calculated from.
 */
public enum DisplayStatus {
    IN_PROGRESS,
    UNDER_REVIEW,
    COMPLETED,
    REJECTED,
    EXPIRED;

    public static DisplayStatus of(TrainingStatus status, ApprovalStatus approval,
                                   LocalDate expiryDate, LocalDate today) {
        if (status == TrainingStatus.IN_PROGRESS) {
            return IN_PROGRESS;
        }
        return switch (approval) {
            case WAITING -> UNDER_REVIEW;
            case INVALID -> REJECTED;
            case APPROVED -> expiryDate != null && expiryDate.isBefore(today) ? EXPIRED : COMPLETED;
        };
    }
}
