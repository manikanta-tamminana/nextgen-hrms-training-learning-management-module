package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.TrainingRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Aggregate queries take an optional {@code employeeId}: null means the whole
 * organisation (administrators), a value limits the result to one person.
 */
public interface TrainingRecordRepository
        extends JpaRepository<TrainingRecord, Long>, JpaSpecificationExecutor<TrainingRecord> {

    @Override
    @EntityGraph(attributePaths = {"employee", "employee.department", "module", "module.type", "instructor",
            "createdBy"})
    Page<TrainingRecord> findAll(Specification<TrainingRecord> specification, Pageable pageable);

    @EntityGraph(attributePaths = {"employee", "employee.department", "module", "module.type",
            "instructor", "reviewedBy", "createdBy"})
    Optional<TrainingRecord> findDetailedById(Long id);

    boolean existsByModuleId(Long moduleId);

    /** Is there another record for this person and module that is not yet approved? */
    @Query("""
            select count(r) > 0 from TrainingRecord r
            where r.employee.employeeId = :employeeId and r.module.id = :moduleId
              and r.approvalStatus <> com.MyNicProject.hrms.entity.ApprovalStatus.APPROVED
              and r.id <> :exceptId
            """)
    boolean existsUnfinished(@Param("employeeId") String employeeId, @Param("moduleId") Long moduleId,
                             @Param("exceptId") Long exceptId);

    /** Is another record for this person and module still in progress or awaiting review? */
    @Query("""
            select count(r) > 0 from TrainingRecord r
            where r.employee.employeeId = :employeeId and r.module.id = :moduleId
              and r.approvalStatus = com.MyNicProject.hrms.entity.ApprovalStatus.WAITING
              and r.id <> :exceptId
            """)
    boolean existsOpen(@Param("employeeId") String employeeId, @Param("moduleId") Long moduleId,
                       @Param("exceptId") Long exceptId);

    /** Null {@code employeeId} means everyone. */
    @Query("""
            select new com.MyNicProject.hrms.repository.RecordState(
                r.id, r.employee.employeeId, r.module.id, r.status, r.approvalStatus, r.expiryDate)
            from TrainingRecord r
            where (:employeeId is null or r.employee.employeeId = :employeeId)
            """)
    List<RecordState> findStates(@Param("employeeId") String employeeId);

    boolean existsByInstructorId(Long instructorId);

    boolean existsByCertificateNumberIgnoreCase(String certificateNumber);

    boolean existsByCertificateNumberIgnoreCaseAndIdNot(String certificateNumber, Long id);

    @Query("""
            select new com.MyNicProject.hrms.repository.StatusCount(
                r.status, r.approvalStatus, count(r),
                sum(case when r.expiryDate < :today then 1L else 0L end))
            from TrainingRecord r
            where (:employeeId is null or r.employee.employeeId = :employeeId)
            group by r.status, r.approvalStatus
            """)
    List<StatusCount> countByStatus(@Param("employeeId") String employeeId, @Param("today") LocalDate today);

    @Query("""
            select new com.MyNicProject.hrms.repository.NamedCount(d.name, count(r))
            from TrainingRecord r join r.employee e left join e.department d
            where (:employeeId is null or e.employeeId = :employeeId)
            group by d.name order by count(r) desc
            """)
    List<NamedCount> countByDepartment(@Param("employeeId") String employeeId);

    @Query("""
            select new com.MyNicProject.hrms.repository.NamedCount(t.name, count(r))
            from TrainingRecord r join r.module m join m.type t
            where (:employeeId is null or r.employee.employeeId = :employeeId)
            group by t.name order by count(r) desc
            """)
    List<NamedCount> countByType(@Param("employeeId") String employeeId);

    @Query("""
            select new com.MyNicProject.hrms.repository.NamedCount(m.name, count(r))
            from TrainingRecord r join r.module m
            where (:employeeId is null or r.employee.employeeId = :employeeId)
            group by m.name order by count(r) desc, m.name
            """)
    List<NamedCount> countByModule(@Param("employeeId") String employeeId, Pageable pageable);

    @Query("""
            select r.createdAt from TrainingRecord r
            where r.createdAt >= :since
              and (:employeeId is null or r.employee.employeeId = :employeeId)
            """)
    List<LocalDateTime> findCreationTimes(@Param("employeeId") String employeeId,
                                          @Param("since") LocalDateTime since);

    @Query("""
            select count(r) from TrainingRecord r
            where r.status = com.MyNicProject.hrms.entity.TrainingStatus.COMPLETED
              and r.approvalStatus = com.MyNicProject.hrms.entity.ApprovalStatus.APPROVED
              and r.expiryDate between :from and :to
              and (:employeeId is null or r.employee.employeeId = :employeeId)
            """)
    long countExpiringBetween(@Param("employeeId") String employeeId,
                              @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Every approved certificate, expired or not. */
    @Query("""
            select new com.MyNicProject.hrms.repository.ApprovedCompletion(
                r.employee.employeeId, r.module.id, r.issueDate)
            from TrainingRecord r
            where r.status = com.MyNicProject.hrms.entity.TrainingStatus.COMPLETED
              and r.approvalStatus = com.MyNicProject.hrms.entity.ApprovalStatus.APPROVED
              and r.issueDate is not null
            """)
    List<ApprovedCompletion> findApprovedCompletions();
}
