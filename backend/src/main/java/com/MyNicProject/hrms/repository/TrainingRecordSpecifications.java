package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.dto.TrainingRecordFilter;
import com.MyNicProject.hrms.entity.*;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class TrainingRecordSpecifications {

    private TrainingRecordSpecifications() {
    }

    public static Specification<TrainingRecord> matching(TrainingRecordFilter filter, LocalDate today) {
        return (record, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<TrainingRecord, Employee> employee = record.join("employee");
            Join<TrainingRecord, TrainingModule> module = record.join("module");

            if (filter.employeeId() != null) {
                predicates.add(cb.equal(employee.get("employeeId"), filter.employeeId()));
            }
            if (filter.departmentId() != null) {
                predicates.add(cb.equal(employee.get("department").get("id"), filter.departmentId()));
            }
            if (filter.moduleId() != null) {
                predicates.add(cb.equal(module.get("id"), filter.moduleId()));
            }
            if (filter.typeId() != null) {
                predicates.add(cb.equal(module.get("type").get("id"), filter.typeId()));
            }
            if (filter.instructorId() != null) {
                predicates.add(cb.equal(record.get("instructor").get("id"), filter.instructorId()));
            }
            if (filter.hasCertificate() != null) {
                predicates.add(filter.hasCertificate()
                        ? cb.isNotNull(record.get("filePath"))
                        : cb.isNull(record.get("filePath")));
            }
            if (filter.status() != null) {
                predicates.add(statusPredicate(filter.status(), record, cb, today));
            }
            if (filter.employeeQuery() != null) {
                String like = SearchPatterns.contains(filter.employeeQuery());
                predicates.add(cb.or(
                        cb.like(cb.lower(employee.get("name")), like, SearchPatterns.ESCAPE),
                        cb.like(cb.lower(employee.get("employeeId")), like, SearchPatterns.ESCAPE)));
            }
            if (filter.moduleQuery() != null) {
                predicates.add(cb.like(cb.lower(module.get("name")),
                        SearchPatterns.contains(filter.moduleQuery()), SearchPatterns.ESCAPE));
            }
            if (filter.query() != null) {
                String like = SearchPatterns.contains(filter.query());
                predicates.add(cb.or(
                        cb.like(cb.lower(employee.get("name")), like, SearchPatterns.ESCAPE),
                        cb.like(cb.lower(employee.get("employeeId")), like, SearchPatterns.ESCAPE),
                        cb.like(cb.lower(module.get("name")), like, SearchPatterns.ESCAPE),
                        cb.like(cb.lower(record.get("certificateNumber")), like, SearchPatterns.ESCAPE)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate statusPredicate(DisplayStatus status, Root<TrainingRecord> record,
                                             CriteriaBuilder cb, LocalDate today) {
        Predicate completed = cb.equal(record.get("status"), TrainingStatus.COMPLETED);
        Path<LocalDate> expiry = record.get("expiryDate");
        return switch (status) {
            case IN_PROGRESS -> cb.equal(record.get("status"), TrainingStatus.IN_PROGRESS);
            case UNDER_REVIEW -> cb.and(completed,
                    cb.equal(record.get("approvalStatus"), ApprovalStatus.WAITING));
            case REJECTED -> cb.and(completed,
                    cb.equal(record.get("approvalStatus"), ApprovalStatus.INVALID));
            case COMPLETED -> cb.and(completed,
                    cb.equal(record.get("approvalStatus"), ApprovalStatus.APPROVED),
                    cb.or(cb.isNull(expiry), cb.greaterThanOrEqualTo(expiry, today)));
            case EXPIRED -> cb.and(completed,
                    cb.equal(record.get("approvalStatus"), ApprovalStatus.APPROVED),
                    cb.lessThan(expiry, today));
        };
    }
}
