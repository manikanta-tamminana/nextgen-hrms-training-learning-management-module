package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.RecommendationRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RecommendationRunRepository extends JpaRepository<RecommendationRun, Long> {

    @Query("""
            select r from RecommendationRun r
            where r.employee.employeeId = :employeeId and r.supersededAt is null
            """)
    Optional<RecommendationRun> findCurrent(@Param("employeeId") String employeeId);

    @EntityGraph(attributePaths = "generatedBy")
    Page<RecommendationRun> findByEmployeeEmployeeId(String employeeId, Pageable pageable);

    /** Runs at once, so that the new current run can be inserted afterwards. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RecommendationRun r set r.supersededAt = :now, r.version = r.version + 1
            where r.employee.employeeId = :employeeId and r.supersededAt is null
            """)
    void supersede(@Param("employeeId") String employeeId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("""
            update RecommendationRun r set r.ai.status = com.MyNicProject.hrms.entity.AiStatus.FAILED,
                r.ai.note = :note where r.ai.status = com.MyNicProject.hrms.entity.AiStatus.PENDING
            """)
    int failPending(@Param("note") String note);

    @Query("select count(r) > 0 from RecommendationRun r join r.gaps g where g.skillId = :skillId")
    boolean mentionsSkill(@Param("skillId") Long skillId);
}
