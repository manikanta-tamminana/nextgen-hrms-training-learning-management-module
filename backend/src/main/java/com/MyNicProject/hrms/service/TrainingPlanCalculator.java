package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.TrainingPlanResponse.Line;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.RecordState;

import java.time.LocalDate;
import java.util.*;

/**
 * Turns rules, enrollments and records into one person's training plan. Plain
 * Java, so every rule can be tested exactly.
 *
 * <ul>
 *   <li>One line per module, with the earliest due date from any source.</li>
 *   <li>A rule's period starts on the later of its start date and the day the employee was added.</li>
 *   <li>An approved certificate that has not expired completes the line, whenever it was earned.</li>
 * </ul>
 */
public final class TrainingPlanCalculator {

    private TrainingPlanCalculator() {
    }

    /** Active rules, for modules still offered, whose target includes this person. */
    public static boolean appliesTo(MandatoryTraining rule, Employee employee) {
        return rule.isActive() && rule.getModule().isActive()
                && (rule.getDepartment() == null || (employee.getDepartment() != null
                && rule.getDepartment().getId().equals(employee.getDepartment().getId())))
                && (rule.getJobRole() == null || (employee.getJobRole() != null
                && rule.getJobRole().getId().equals(employee.getJobRole().getId())));
    }

    /**
     * @param rules       any rules; only those that apply are used
     * @param enrollments this employee's enrollments
     * @param records     this employee's training records
     */
    public static List<Line> plan(Employee employee, List<MandatoryTraining> rules, List<Enrollment> enrollments,
                                  List<RecordState> records, LocalDate today) {
        Map<Long, Draft> drafts = new HashMap<>();
        LocalDate joined = employee.getCreatedAt().toLocalDate();
        for (MandatoryTraining rule : rules) {
            if (appliesTo(rule, employee)) {
                Draft draft = drafts.computeIfAbsent(rule.getModule().getId(), id -> new Draft(rule.getModule()));
                draft.mandatory = true;
                LocalDate start = rule.getStartDate().isAfter(joined) ? rule.getStartDate() : joined;
                draft.dueBy(start.plusDays(rule.getDueWithinDays()));
            }
        }
        for (Enrollment enrollment : enrollments) {
            Draft draft = drafts.computeIfAbsent(enrollment.getModule().getId(),
                    id -> new Draft(enrollment.getModule()));
            draft.enrollment = enrollment;
            draft.dueBy(enrollment.getDueDate());
        }
        Map<Long, List<RecordState>> byModule = new HashMap<>();
        records.forEach(record -> byModule.computeIfAbsent(record.moduleId(), id -> new ArrayList<>()).add(record));

        // Overdue work first, then by due date; finished work last.
        return drafts.values().stream()
                .map(draft -> draft.toLine(byModule.getOrDefault(draft.module.getId(), List.of()), today))
                .sorted(Comparator.comparing((Line line) -> urgency(line.status()))
                        .thenComparing(Line::dueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Line::module))
                .toList();
    }

    private static int urgency(AssignmentStatus status) {
        return switch (status) {
            case OVERDUE -> 0;
            case CORRECTION_NEEDED -> 1;
            case NOT_STARTED, IN_PROGRESS -> 2;
            case UNDER_REVIEW -> 3;
            case COMPLETED -> 4;
        };
    }

    private static final class Draft {
        private final TrainingModule module;
        private boolean mandatory;
        private LocalDate due;
        private Enrollment enrollment;

        private Draft(TrainingModule module) {
            this.module = module;
        }

        private void dueBy(LocalDate date) {
            if (date != null && (due == null || date.isBefore(due))) {
                due = date;
            }
        }

        private Line toLine(List<RecordState> records, LocalDate today) {
            RecordState valid = newest(records, r -> r.status() == TrainingStatus.COMPLETED
                    && r.approvalStatus() == ApprovalStatus.APPROVED
                    && (r.expiryDate() == null || !r.expiryDate().isBefore(today)));
            RecordState waiting = newest(records, r -> r.status() == TrainingStatus.COMPLETED
                    && r.approvalStatus() == ApprovalStatus.WAITING);
            RecordState rejected = newest(records, r -> r.approvalStatus() == ApprovalStatus.INVALID);
            RecordState started = newest(records, r -> r.status() == TrainingStatus.IN_PROGRESS);

            AssignmentStatus status;
            RecordState behind;
            if (valid != null) {
                status = AssignmentStatus.COMPLETED;
                behind = valid;
            } else if (waiting != null) {
                // Submitted work is not held against the employee while an officer decides.
                status = AssignmentStatus.UNDER_REVIEW;
                behind = waiting;
            } else {
                behind = rejected != null ? rejected : started;
                if (due != null && due.isBefore(today)) {
                    status = AssignmentStatus.OVERDUE;
                } else if (rejected != null) {
                    status = AssignmentStatus.CORRECTION_NEEDED;
                } else {
                    status = started != null ? AssignmentStatus.IN_PROGRESS : AssignmentStatus.NOT_STARTED;
                }
            }
            LocalDate expiredOn = valid != null ? null : records.stream()
                    .filter(r -> r.approvalStatus() == ApprovalStatus.APPROVED && r.expiryDate() != null
                            && r.expiryDate().isBefore(today))
                    .map(RecordState::expiryDate)
                    .max(Comparator.naturalOrder())
                    .orElse(null);
            return new Line(module.getId(), module.getName(), module.getType().getName(), mandatory, due, status,
                    enrollment == null ? null : enrollment.getId(),
                    enrollment != null && enrollment.isSelfChosen(),
                    enrollment == null ? null : enrollment.getAssignedBy().getName(),
                    behind == null ? null : behind.recordId(), expiredOn);
        }

        private static RecordState newest(List<RecordState> records,
                                          java.util.function.Predicate<RecordState> matching) {
            return records.stream().filter(matching)
                    .max(Comparator.comparing(RecordState::recordId))
                    .orElse(null);
        }
    }
}
