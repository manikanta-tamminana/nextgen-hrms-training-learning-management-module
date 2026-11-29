package com.MyNicProject.hrms.repository;

import java.time.LocalDate;

public record ApprovedCompletion(String employeeId, Long moduleId, LocalDate issueDate) {
}
