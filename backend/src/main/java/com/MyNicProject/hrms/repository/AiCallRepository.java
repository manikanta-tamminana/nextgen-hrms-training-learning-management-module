package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.AiCall;
import com.MyNicProject.hrms.entity.AiFeature;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface AiCallRepository extends JpaRepository<AiCall, Long> {

    @Query("""
            select count(c) from AiCall c
            where c.employee.employeeId = :employeeId and c.feature in :features and c.createdAt > :since
            """)
    long countForEmployee(@Param("employeeId") String employeeId,
                          @Param("features") Collection<AiFeature> features,
                          @Param("since") LocalDateTime since);

    @Query("select coalesce(sum(c.inputTokens + c.outputTokens), 0) from AiCall c where c.createdAt > :since")
    long tokensSince(@Param("since") LocalDateTime since);

    @Query("""
            select new com.MyNicProject.hrms.repository.AiUsageRow(
                c.feature, c.provider, c.model, c.outcome, count(c), sum(c.inputTokens), sum(c.outputTokens),
                sum(c.estimatedCostUsd), count(c.estimatedCostUsd))
            from AiCall c where c.createdAt > :since
            group by c.feature, c.provider, c.model, c.outcome
            order by c.feature, c.provider, c.model, c.outcome
            """)
    List<AiUsageRow> summarise(@Param("since") LocalDateTime since);
}
