package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** What the API returns for a record. The server file path is deliberately absent. */
public record TrainingRecordResponse(
        Long id,
        String employeeId,
        String employeeName,
        String department,
        Long moduleId,
        String moduleName,
        String trainingType,
        Long instructorId,
        String instructorName,
        TrainingStatus status,
        ApprovalStatus approvalStatus,
        DisplayStatus displayStatus,
        LocalDate issueDate,
        LocalDate expiryDate,
        String certificateNumber,
        String remarks,
        String adminRemarks,
        String reviewedBy,
        LocalDateTime reviewedAt,
        boolean hasCertificate,
        String fileName,
        LocalDateTime createdAt,
        /** Changes on every update; a review must quote it. */
        long version,
        /** True when a reporting officer entered the record for the employee. */
        boolean enteredByOfficer) {

    public static TrainingRecordResponse from(TrainingRecord record, LocalDate today) {
        return from(record, today, null);
    }

    public static TrainingRecordResponse from(TrainingRecord record, LocalDate today, String reviewerName) {
        var employee = record.getEmployee();
        var module = record.getModule();
        var instructor = record.getInstructor();
        return new TrainingRecordResponse(
                record.getId(),
                employee.getEmployeeId(),
                employee.getName(),
                employee.getDepartment() == null ? null : employee.getDepartment().getName(),
                module.getId(),
                module.getName(),
                module.getType().getName(),
                instructor == null ? null : instructor.getId(),
                instructor == null ? null : instructor.getName(),
                record.getStatus(),
                record.getApprovalStatus(),
                record.displayStatus(today),
                record.getIssueDate(),
                record.getExpiryDate(),
                record.getCertificateNumber(),
                record.getRemarks(),
                record.getAdminRemarks(),
                reviewerName,
                record.getReviewedAt(),
                record.getFilePath() != null,
                record.getFileName(),
                record.getCreatedAt(),
                record.getVersion(),
                record.enteredForEmployee());
    }
}
