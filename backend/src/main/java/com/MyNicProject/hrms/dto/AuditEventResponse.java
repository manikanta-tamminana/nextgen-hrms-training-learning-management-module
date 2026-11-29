package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.AuditAction;
import com.MyNicProject.hrms.entity.AuditEvent;
import com.MyNicProject.hrms.entity.AuditedType;

import java.time.LocalDateTime;

public record AuditEventResponse(Long id, LocalDateTime occurredAt, String actorId, String actorName,
                                 AuditAction action, AuditedType entityType, String entityId,
                                 String employeeId, String employeeName, String details) {

    public static AuditEventResponse from(AuditEvent event) {
        var actor = event.getActor();
        var subject = event.getSubject();
        return new AuditEventResponse(event.getId(), event.getOccurredAt(),
                actor == null ? null : actor.getEmployeeId(), actor == null ? null : actor.getName(),
                event.getAction(), event.getEntityType(), event.getEntityId(),
                subject == null ? null : subject.getEmployeeId(), subject == null ? null : subject.getName(),
                event.getDetails());
    }
}
