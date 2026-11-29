package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, String>, JpaSpecificationExecutor<Employee> {

    @Override
    @EntityGraph(attributePaths = {"department", "jobRole"})
    Page<Employee> findAll(Specification<Employee> specification, Pageable pageable);

    @Query("select e from Employee e left join fetch e.department left join fetch e.jobRole where e.employeeId = :id")
    Optional<Employee> findWithDepartment(@Param("id") String employeeId);

    /** Everyone with one of these account states, with department and job role loaded. */
    @Query("""
            select e from Employee e left join fetch e.department left join fetch e.jobRole
            where e.accountStatus in :statuses
            """)
    List<Employee> findByAccountStatuses(@Param("statuses") Collection<AccountStatus> statuses);

    boolean existsByDepartmentId(Long departmentId);

    boolean existsByJobRoleId(Long jobRoleId);

    long countByRoleAndAccountStatus(Role role, AccountStatus accountStatus);

    long countByAccountStatus(AccountStatus accountStatus);
}
