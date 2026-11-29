package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.DisplayStatus;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.TrainingRecordService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/training-records")
@RequiredArgsConstructor
public class TrainingRecordController {

    private final TrainingRecordService records;

    /** Employees receive only their own records, whatever filters they send. */
    @GetMapping
    public PageResponse<TrainingRecordResponse> search(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String employeeId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false) Long typeId,
            @RequestParam(required = false) Long instructorId,
            @RequestParam(required = false) DisplayStatus status,
            @RequestParam(required = false) Boolean hasCertificate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        TrainingRecordFilter filter = TrainingRecordFilter.builder()
                .query(q).employeeId(employeeId).departmentId(departmentId).moduleId(moduleId)
                .typeId(typeId).instructorId(instructorId).status(status).hasCertificate(hasCertificate)
                .build();
        return records.search(user, filter, TrainingRecordService.pageRequest(page, size, sort, direction));
    }

    @GetMapping("/{id}")
    public TrainingRecordResponse get(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        return records.get(user, id);
    }

    /** Multipart: JSON part "data" and, for completed training, file part "certificateFile". */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingRecordResponse create(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestPart("data") TrainingRecordRequest request,
            @RequestPart(value = "certificateFile", required = false) MultipartFile file) {
        return records.create(user, request, file);
    }

    @PutMapping("/{id}")
    public TrainingRecordResponse update(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
                                         @Valid @RequestBody TrainingRecordUpdateRequest request) {
        return records.update(user, id, request);
    }

    @PostMapping(value = "/{id}/certificate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TrainingRecordResponse submitCertificate(
            @AuthenticationPrincipal CurrentUser user, @PathVariable Long id,
            @Valid @RequestPart("data") CertificateSubmissionRequest request,
            @RequestPart("certificateFile") MultipartFile file) {
        return records.submitCertificate(user, id, request, file);
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public TrainingRecordResponse review(@AuthenticationPrincipal CurrentUser admin, @PathVariable Long id,
                                         @Valid @RequestBody ReviewRequest request) {
        return records.review(admin, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        records.delete(user, id);
    }

    @GetMapping("/{id}/certificate")
    public ResponseEntity<Resource> certificate(@AuthenticationPrincipal CurrentUser user, @PathVariable Long id) {
        var download = records.certificate(user, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(download.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(download.content());
    }
}
