package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.SkillRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SkillRequirementRepository extends JpaRepository<SkillRequirement, Long> {

    @Query("""
            select r from SkillRequirement r join fetch r.skill s
            left join fetch r.department left join fetch r.jobRole
            order by s.name, r.id
            """)
    List<SkillRequirement> findAllWithDetails();

    /** Requirements of active skills that apply to someone in this department with this job role. */
    @Query("""
            select r from SkillRequirement r join fetch r.skill s
            where s.active = true
              and (r.department is null or r.department.id = :departmentId)
              and (r.jobRole is null or r.jobRole.id = :jobRoleId)
            """)
    List<SkillRequirement> findApplicable(@Param("departmentId") Long departmentId,
                                          @Param("jobRoleId") Long jobRoleId);

    List<SkillRequirement> findBySkillId(Long skillId);

    boolean existsBySkillId(Long skillId);

    boolean existsByDepartmentId(Long departmentId);

    boolean existsByJobRoleId(Long jobRoleId);
}
