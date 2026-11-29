package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.MandatoryTraining;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MandatoryTrainingRepository extends JpaRepository<MandatoryTraining, Long> {

    @Query("""
            select r from MandatoryTraining r join fetch r.module m join fetch m.type
            left join fetch r.department left join fetch r.jobRole
            order by m.name, r.id
            """)
    List<MandatoryTraining> findAllWithDetails();

    List<MandatoryTraining> findByModuleId(Long moduleId);

    boolean existsByModuleId(Long moduleId);

    boolean existsByDepartmentId(Long departmentId);

    boolean existsByJobRoleId(Long jobRoleId);
}
