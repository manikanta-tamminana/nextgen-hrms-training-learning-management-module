package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.AuditEventResponse;
import com.MyNicProject.hrms.dto.PageResponse;
import com.MyNicProject.hrms.entity.AuditAction;
import com.MyNicProject.hrms.entity.AuditedType;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.AuditService;
import com.MyNicProject.hrms.service.TrainingRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService audit;
    private final TrainingRecordService records;

    @GetMapping("/audit-events")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<AuditEventResponse> events(@RequestParam(required = false) String employeeId,
                                                   @RequestParam(required = false) AuditedType entityType,
                                                   @RequestParam(required = false) String entityId,
                                                   @RequestParam(required = false) AuditAction action,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return audit.search(employeeId, entityType, entityId, action, page, size);
    }

    /** What happened to one training record. Reporting officers, or the record's owner. */
    @GetMapping("/training-records/{id}/history")
    public PageResponse<AuditEventResponse> recordHistory(@AuthenticationPrincipal CurrentUser user,
                                                          @PathVariable Long id,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "50") int size) {
        // Reading the record applies the access rule: someone else's is reported as missing.
        records.get(user, id);
        return audit.search(null, AuditedType.TRAINING_RECORD, String.valueOf(id), null, page, size);
    }
}
