package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.AuditEventResponse;
import com.MyNicProject.hrms.dto.PageResponse;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.AuditEventRepository;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * The history of important changes. An event is saved in the same transaction as
 * the change it describes, so neither can exist without the other. Details must
 * never contain passwords, tokens or file contents.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AuditService {

    private static final int MAX_DETAILS = 2000;
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditEventRepository events;
    private final EmployeeRepository employees;
    private final Clock clock;

    /**
     * @param actorId   who did it
     * @param subjectId whose data it concerns, or null
     * @param details   short plain text, or null
     */
    public void record(String actorId, AuditAction action, AuditedType type, Object entityId, String subjectId,
                       String details) {
        events.save(AuditEvent.builder()
                .occurredAt(LocalDateTime.now(clock))
                .actor(actorId == null ? null : employees.getReferenceById(actorId))
                .action(action)
                .entityType(type)
                .entityId(String.valueOf(entityId))
                .subject(subjectId == null ? null : employees.getReferenceById(subjectId))
                .details(details == null || details.length() <= MAX_DETAILS
                        ? details : details.substring(0, MAX_DETAILS))
                .build());
    }

    /** Newest first. Every filter is optional. */
    @Transactional(readOnly = true)
    public PageResponse<AuditEventResponse> search(String employeeId, AuditedType type, String entityId,
                                                   AuditAction action, int page, int size) {
        Specification<AuditEvent> filter = (event, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (employeeId != null && !employeeId.isBlank()) {
                predicates.add(cb.equal(event.get("subject").get("employeeId"), employeeId.trim()));
            }
            if (type != null) {
                predicates.add(cb.equal(event.get("entityType"), type));
            }
            if (entityId != null && !entityId.isBlank()) {
                predicates.add(cb.equal(event.get("entityId"), entityId.trim()));
            }
            if (action != null) {
                predicates.add(cb.equal(event.get("action"), action));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        var request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "id"));
        return PageResponse.of(events.findAll(filter, request), AuditEventResponse::from);
    }
}
