package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.LearningRoadmap;
import com.MyNicProject.hrms.entity.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface LearningRoadmapRepository extends JpaRepository<LearningRoadmap, Long> {

    @Query("""
            select r from LearningRoadmap r
            where r.employee.employeeId = :employeeId and r.supersededAt is null
            """)
    Optional<LearningRoadmap> findCurrent(@Param("employeeId") String employeeId);

    Page<LearningRoadmap> findByEmployeeEmployeeId(String employeeId, Pageable pageable);

    /** An employee's history leaves out rejected plans. */
    Page<LearningRoadmap> findByEmployeeEmployeeIdAndStatusNot(String employeeId, ReviewStatus status,
                                                               Pageable pageable);

    @Query(value = """
            select r from LearningRoadmap r join fetch r.employee e left join fetch e.department
            where r.status = :status and r.supersededAt is null order by r.createdAt, r.id
            """,
            countQuery = """
                    select count(r) from LearningRoadmap r
                    where r.status = :status and r.supersededAt is null
                    """)
    Page<LearningRoadmap> findCurrentByStatus(@Param("status") ReviewStatus status, Pageable pageable);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update LearningRoadmap r set r.supersededAt = :now, r.version = r.version + 1
            where r.employee.employeeId = :employeeId and r.supersededAt is null
            """)
    void supersede(@Param("employeeId") String employeeId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("""
            update LearningRoadmap r set r.ai.status = com.MyNicProject.hrms.entity.AiStatus.FAILED,
                r.ai.note = :note where r.ai.status = com.MyNicProject.hrms.entity.AiStatus.PENDING
            """)
    int failPending(@Param("note") String note);

    @Query("select count(s) > 0 from RoadmapStep s where s.moduleId = :moduleId")
    boolean usesModule(@Param("moduleId") Long moduleId);

    @Query("select count(r) > 0 from LearningRoadmap r join r.targets t where t.skillId = :skillId")
    boolean mentionsSkill(@Param("skillId") Long skillId);
}
