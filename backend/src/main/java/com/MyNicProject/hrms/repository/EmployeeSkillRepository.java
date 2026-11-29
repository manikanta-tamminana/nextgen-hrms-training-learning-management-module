package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.EmployeeSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeSkillRepository extends JpaRepository<EmployeeSkill, Long> {

    @Query("""
            select e from EmployeeSkill e join fetch e.skill s left join fetch e.verifiedBy
            where e.employee.employeeId = :employeeId and s.active = true
            """)
    List<EmployeeSkill> findActiveForEmployee(@Param("employeeId") String employeeId);

    /** Ratings of active skills for everyone with one of these account states. */
    @Query("""
            select e from EmployeeSkill e join fetch e.skill s join fetch e.employee p
            left join fetch e.verifiedBy
            where s.active = true and p.accountStatus in :statuses
            """)
    List<EmployeeSkill> findActiveByAccountStatuses(@Param("statuses") Collection<AccountStatus> statuses);

    Optional<EmployeeSkill> findByEmployeeEmployeeIdAndSkillId(String employeeId, Long skillId);

    boolean existsBySkillId(Long skillId);
}
