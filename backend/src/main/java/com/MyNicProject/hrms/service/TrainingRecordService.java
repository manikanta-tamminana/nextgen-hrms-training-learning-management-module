package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.entity.AuditedType;
import com.MyNicProject.hrms.entity.AuditAction;
import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

/**
 * Training record rules.
 *
 * <pre>
 *   IN_PROGRESS --certificate--> COMPLETED / WAITING --review--> APPROVED
 *                                     ^                     \--> INVALID
 *                                     '------ new certificate -------'
 * </pre>
 *
 * Employees create, edit, complete and delete only their own records, and edit
 * them only while in progress or rejected. Approved records stay.
 * Administrators see everything and review, but never their own record.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class TrainingRecordService {

    private static final Map<String, String> SORTABLE = Map.of(
            "createdAt", "createdAt",
            "issueDate", "issueDate",
            "employee", "employee.name",
            "module", "module.name",
            "status", "status");
    private static final int MAX_PAGE_SIZE = 100;

    private final TrainingRecordRepository records;
    private final EmployeeRepository employees;
    private final TrainingModuleRepository modules;
    private final InstructorRepository instructors;
    private final CertificateStorage storage;
    private final AuditService audit;
    private final Clock clock;

    /** Builds a safe page request: only known sort keys, bounded size. */
    public static Pageable pageRequest(int page, int size, String sort, String direction) {
        String property = SORTABLE.get(sort);
        if (property == null) {
            throw ApiException.badRequest("Cannot sort by '" + sort + "'");
        }
        Sort.Direction order = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(order, property).and(Sort.by(Sort.Direction.DESC, "id")));
    }

    @Transactional(readOnly = true)
    public PageResponse<TrainingRecordResponse> search(CurrentUser user, TrainingRecordFilter filter,
                                                       Pageable pageable) {
        // The ownership limit is applied here, so no caller can forget it.
        TrainingRecordFilter scoped = user.isAdmin()
                ? filter
                : filter.toBuilder().employeeId(user.employeeId()).build();
        LocalDate today = today();
        return PageResponse.of(
                records.findAll(TrainingRecordSpecifications.matching(scoped, today), pageable),
                record -> TrainingRecordResponse.from(record, today));
    }

    @Transactional(readOnly = true)
    public TrainingRecordResponse get(CurrentUser user, Long id) {
        return response(visible(user, id));
    }

    public TrainingRecordResponse create(CurrentUser user, TrainingRecordRequest request, MultipartFile file) {
        boolean completed = request.status() == TrainingStatus.COMPLETED;
        boolean hasFile = file != null && !file.isEmpty();
        if (!completed && hasFile) {
            throw ApiException.badRequest("Attach a certificate only to completed training");
        }
        if (completed && !hasFile) {
            throw ApiException.badRequest("Attach the certificate for completed training");
        }
        Employee owner = ownerFor(user, request.employeeId());
        String ownerId = owner.getEmployeeId();

        TrainingRecord record = new TrainingRecord();
        record.setEmployee(owner);
        record.setCreatedBy(employees.getReferenceById(user.employeeId()));
        record.setStatus(request.status());
        record.setCreatedAt(LocalDateTime.now(clock));
        applyDetails(record, request.moduleId(), request.instructorId(), request.issueDate(),
                request.expiryDate(), request.certificateNumber(), request.remarks());
        requireNoOtherUnfinished(record, record.getModule().getId());
        if (completed) {
            attach(record, storage.store(file));
        }
        TrainingRecord saved = records.saveAndFlush(record);
        audit.record(user.employeeId(), AuditAction.RECORD_CREATED, AuditedType.TRAINING_RECORD, saved.getId(),
                ownerId, "module=" + saved.getModule().getName() + "; status=" + saved.getStatus()
                        + (completed ? "; certificate=" + saved.getCertificateNumber() : ""));
        return response(saved);
    }

    public TrainingRecordResponse update(CurrentUser user, Long id, TrainingRecordUpdateRequest request) {
        TrainingRecord record = changeable(user, id);
        // Locked while under review too, so an officer never approves details that just changed.
        if (!awaitingEmployee(record)) {
            throw ApiException.conflict("A record under review or approved can no longer be edited");
        }
        if (!record.getModule().getId().equals(request.moduleId())) {
            requireNoOtherUnfinished(record, request.moduleId());
        }
        applyDetails(record, request.moduleId(), request.instructorId(), request.issueDate(),
                request.expiryDate(), request.certificateNumber(), request.remarks());
        records.flush();
        return response(record);
    }

    /** Completes training in progress, or replaces a rejected certificate. */
    public TrainingRecordResponse submitCertificate(CurrentUser user, Long id,
                                                    CertificateSubmissionRequest request, MultipartFile file) {
        TrainingRecord record = changeable(user, id);
        if (!awaitingEmployee(record)) {
            throw ApiException.conflict("A certificate has already been submitted for this record");
        }
        // Only possible when a rejected record sits beside a newer one.
        String ownerId = record.getEmployee().getEmployeeId();
        if (records.existsOpen(ownerId, record.getModule().getId(), record.getId())) {
            throw ApiException.conflict("Another record for this module is already open. Finish or delete it first");
        }
        String previousFile = record.getFilePath();
        record.setStatus(TrainingStatus.COMPLETED);
        record.setApprovalStatus(ApprovalStatus.WAITING);
        record.setAdminRemarks(null);
        record.setReviewedBy(null);
        record.setReviewedAt(null);
        applyDetails(record, record.getModule().getId(),
                record.getInstructor() == null ? null : record.getInstructor().getId(),
                request.issueDate(), request.expiryDate(), request.certificateNumber(),
                request.remarks() == null ? record.getRemarks() : request.remarks());
        attach(record, storage.store(file));
        records.flush();
        storage.deleteAfterCommit(previousFile);
        audit.record(user.employeeId(), AuditAction.CERTIFICATE_SUBMITTED, AuditedType.TRAINING_RECORD, id,
                ownerId, "certificate=" + record.getCertificateNumber()
                        + "; issued=" + record.getIssueDate());
        return response(record);
    }

    public TrainingRecordResponse review(CurrentUser admin, Long id, ReviewRequest request) {
        if (!admin.isAdmin()) {
            throw ApiException.forbidden("Only a reporting officer can review records");
        }
        if (request.decision() == ApprovalStatus.WAITING) {
            throw ApiException.badRequest("Choose Approved or Invalid");
        }
        String remarks = trimToNull(request.remarks());
        if (request.decision() == ApprovalStatus.INVALID && remarks == null) {
            throw ApiException.badRequest("Explain why the certificate is invalid");
        }
        TrainingRecord record = require(id);
        if (record.getEmployee().getEmployeeId().equals(admin.employeeId())) {
            throw ApiException.forbidden("You cannot review your own training record");
        }
        // A decision applies only to what was on screen. The @Version column covers
        // changes made while this transaction is running.
        if (record.getVersion() != request.version()) {
            throw ApiException.conflict("This record changed after you opened it. Check it again before deciding");
        }
        if (record.getStatus() != TrainingStatus.COMPLETED) {
            throw ApiException.conflict("Only completed training can be reviewed");
        }
        record.setApprovalStatus(request.decision());
        record.setAdminRemarks(remarks);
        record.setReviewedBy(employees.getReferenceById(admin.employeeId()));
        record.setReviewedAt(LocalDateTime.now(clock));
        records.flush();
        audit.record(admin.employeeId(), request.decision() == ApprovalStatus.APPROVED
                        ? AuditAction.RECORD_APPROVED : AuditAction.RECORD_REJECTED,
                AuditedType.TRAINING_RECORD, id, record.getEmployee().getEmployeeId(),
                "certificate=" + record.getCertificateNumber() + (remarks == null ? "" : "; remarks=" + remarks));
        log.info("'{}' marked training record {} as {}", admin.employeeId(), id, request.decision());
        return response(record);
    }

    public void delete(CurrentUser user, Long id) {
        TrainingRecord record = changeable(user, id);
        // Approved certificates are evidence for skills and compliance.
        if (record.getStatus() == TrainingStatus.COMPLETED
                && record.getApprovalStatus() == ApprovalStatus.APPROVED) {
            throw ApiException.conflict("An approved record cannot be deleted");
        }
        String file = record.getFilePath();
        String ownerId = record.getEmployee().getEmployeeId();
        String summary = "module=" + record.getModule().getName() + "; status=" + record.getStatus()
                + "; approval=" + record.getApprovalStatus();
        records.delete(record);
        records.flush();
        storage.deleteAfterCommit(file);
        audit.record(user.employeeId(), AuditAction.RECORD_DELETED, AuditedType.TRAINING_RECORD, id,
                ownerId, summary);
        log.info("'{}' deleted training record {}", user.employeeId(), id);
    }

    @Transactional(readOnly = true)
    public CertificateDownload certificate(CurrentUser user, Long id) {
        TrainingRecord record = visible(user, id);
        if (record.getFilePath() == null) {
            throw ApiException.notFound("This record has no certificate file");
        }
        return new CertificateDownload(storage.load(record.getFilePath()),
                record.getFileName() == null ? "certificate" : record.getFileName(),
                record.getFileType() == null ? "application/octet-stream" : record.getFileType());
    }

    /** Courses may be repeated, but only after the earlier attempt has been approved or removed. */
    private void requireNoOtherUnfinished(TrainingRecord record, Long moduleId) {
        long self = record.getId() == null ? -1 : record.getId();
        if (records.existsUnfinished(record.getEmployee().getEmployeeId(), moduleId, self)) {
            String who = record.enteredForEmployee() ? "This employee already has" : "You already have";
            throw ApiException.conflict(who + " an unfinished record for this module. Continue that one or delete it");
        }
    }

    /** True while the next step belongs to the employee. */
    private static boolean awaitingEmployee(TrainingRecord record) {
        return record.getStatus() == TrainingStatus.IN_PROGRESS
                || record.getApprovalStatus() == ApprovalStatus.INVALID;
    }

    private void applyDetails(TrainingRecord record, Long moduleId, Long instructorId, LocalDate issueDate,
                              LocalDate expiryDate, String certificateNumber, String remarks) {
        TrainingModule module = modules.findById(moduleId)
                .orElseThrow(() -> ApiException.badRequest("Unknown training module"));
        boolean newModule = record.getModule() == null || !record.getModule().getId().equals(module.getId());
        if (newModule && !module.isActive()) {
            throw ApiException.badRequest("This training module is no longer offered");
        }
        Instructor instructor = null;
        if (instructorId != null) {
            instructor = instructors.findById(instructorId)
                    .orElseThrow(() -> ApiException.badRequest("Unknown instructor"));
            Long previous = record.getInstructor() == null ? null : record.getInstructor().getId();
            if (!Objects.equals(previous, instructorId) && !instructor.isActive()) {
                throw ApiException.badRequest("This instructor is no longer available");
            }
        }

        String number = trimToNull(certificateNumber);
        if (record.getStatus() == TrainingStatus.COMPLETED) {
            if (number == null) {
                throw ApiException.badRequest("Certificate number is required for completed training");
            }
            if (issueDate == null) {
                throw ApiException.badRequest("Issue date is required for completed training");
            }
        }
        if (issueDate != null && issueDate.isAfter(today())) {
            throw ApiException.badRequest("Issue date cannot be in the future");
        }
        if (expiryDate != null && (issueDate == null || expiryDate.isBefore(issueDate))) {
            throw ApiException.badRequest("Expiry date must be on or after the issue date");
        }
        if (number != null) {
            boolean taken = record.getId() == null
                    ? records.existsByCertificateNumberIgnoreCase(number)
                    : records.existsByCertificateNumberIgnoreCaseAndIdNot(number, record.getId());
            if (taken) {
                throw ApiException.conflict("This certificate number is already registered");
            }
        }

        record.setModule(module);
        record.setInstructor(instructor);
        record.setIssueDate(issueDate);
        record.setExpiryDate(expiryDate);
        record.setCertificateNumber(number);
        record.setRemarks(trimToNull(remarks));
    }

    private void attach(TrainingRecord record, CertificateStorage.StoredFile file) {
        record.setFilePath(file.storedName());
        record.setFileName(file.originalName());
        record.setFileType(file.contentType());
    }

    private TrainingRecord require(Long id) {
        return records.findDetailedById(id)
                .orElseThrow(() -> ApiException.notFound("Training record not found"));
    }

    /** Others' records are reported as missing, so IDs can not be probed. */
    private TrainingRecord visible(CurrentUser user, Long id) {
        TrainingRecord record = require(id);
        if (!user.isAdmin() && !record.getEmployee().getEmployeeId().equals(user.employeeId())) {
            throw ApiException.notFound("Training record not found");
        }
        return record;
    }

    /**
     * The employee may change their own record. A reporting officer may also change
     * one that an officer entered for someone, but never one the employee entered.
     */
    private TrainingRecord changeable(CurrentUser user, Long id) {
        TrainingRecord record = visible(user, id);
        boolean own = record.getEmployee().getEmployeeId().equals(user.employeeId());
        if (!own && !(user.isAdmin() && record.enteredForEmployee())) {
            throw ApiException.forbidden("Only the employee who owns this record can change it");
        }
        return record;
    }

    /** Whose record a new one is. Officers may enter records for active staff. */
    private Employee ownerFor(CurrentUser user, String requested) {
        // An employee's records are always their own, whatever the request says.
        String id = !user.isAdmin() || trimToNull(requested) == null ? user.employeeId() : requested.trim();
        boolean own = id.equals(user.employeeId());
        Employee owner = employees.findById(id)
                .orElseThrow(() -> ApiException.badRequest("Unknown employee"));
        if (!own && !TrainingAssignmentService.COUNTED.contains(owner.getAccountStatus())) {
            throw ApiException.conflict("This account is not active, so records cannot be added for it");
        }
        return owner;
    }

    private TrainingRecordResponse response(TrainingRecord record) {
        // The reviewer may be an uninitialised reference; reading the name inside the transaction loads it.
        String reviewer = record.getReviewedBy() == null ? null : record.getReviewedBy().getName();
        return TrainingRecordResponse.from(record, today(), reviewer);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record CertificateDownload(Resource content, String fileName, String contentType) {
    }
}
