package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.ApprovalStatus;
import com.MyNicProject.hrms.entity.TrainingStatus;

/** {@code pastExpiry} is how many of the {@code total} rows have an expiry date in the past. */
public record StatusCount(TrainingStatus status, ApprovalStatus approvalStatus, Long total, Long pastExpiry) {
}
