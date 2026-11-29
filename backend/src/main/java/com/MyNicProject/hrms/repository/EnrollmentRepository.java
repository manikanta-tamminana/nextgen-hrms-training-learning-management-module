package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.Enrollment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    @Query("""
            select e from Enrollment e join fetch e.module m join fetch m.type
            join fetch e.assignedBy join fetch e.employee
            where e.employee.employeeId = :employeeId
            """)
    List<Enrollment> findForEmployee(@Param("employeeId") String employeeId);

    @Query("""
            select e from Enrollment e join fetch e.module m join fetch m.type
            join fetch e.assignedBy join fetch e.employee
            """)
    List<Enrollment> findAllWithDetails();

    boolean existsByEmployeeEmployeeIdAndModuleId(String employeeId, Long moduleId);

    boolean existsByModuleId(Long moduleId);
}
