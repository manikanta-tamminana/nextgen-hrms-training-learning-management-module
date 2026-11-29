package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.WorkforceInsight;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkforceInsightRepository extends JpaRepository<WorkforceInsight, Long> {

    @Override
    @EntityGraph(attributePaths = "generatedBy")
    Page<WorkforceInsight> findAll(Pageable pageable);

    @Modifying
    @Query("""
            update WorkforceInsight i set i.ai.status = com.MyNicProject.hrms.entity.AiStatus.FAILED,
                i.ai.note = :note where i.ai.status = com.MyNicProject.hrms.entity.AiStatus.PENDING
            """)
    int failPending(@Param("note") String note);
}
