package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.ApprovalStatus;
import com.MyNicProject.hrms.entity.TrainingStatus;

import java.time.LocalDate;

/** The little a training plan needs to know about a record. */
public record RecordState(Long recordId, String employeeId, Long moduleId, TrainingStatus status,
                          ApprovalStatus approvalStatus, LocalDate expiryDate) {
}
