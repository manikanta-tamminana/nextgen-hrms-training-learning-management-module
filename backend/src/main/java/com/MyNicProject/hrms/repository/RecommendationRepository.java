package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.Recommendation;
import com.MyNicProject.hrms.entity.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {

    /** Recommendations in current runs only; older ones can no longer be decided. */
    @Query(value = """
            select r from Recommendation r join fetch r.run u join fetch u.employee e
            left join fetch e.department
            where r.status = :status and u.supersededAt is null
            order by u.createdAt, u.id, r.rankNo
            """,
            countQuery = """
                    select count(r) from Recommendation r
                    where r.status = :status and r.run.supersededAt is null
                    """)
    Page<Recommendation> findCurrentByStatus(@Param("status") ReviewStatus status, Pageable pageable);

    boolean existsByModuleId(Long moduleId);
}
