package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.AssignmentStatus;

import java.time.LocalDate;
import java.util.List;

public record TrainingPlanResponse(String employeeId, String name, List<Line> items) {

    /**
     * One module a person is expected or has chosen to take.
     *
     * @param dueDate      the earliest date from any rule or enrollment, or null
     * @param enrollmentId set when there is an individual enrollment
     * @param recordId     the training record behind the status, if there is one
     * @param expiredOn    when an earlier certificate lapsed, if nothing valid replaces it
     */
    public record Line(Long moduleId, String module, String trainingType, boolean mandatory, LocalDate dueDate,
                       AssignmentStatus status, Long enrollmentId, boolean selfChosen, String assignedBy,
                       Long recordId, LocalDate expiredOn) {
    }
}
