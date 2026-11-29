package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.ModuleSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ModuleSkillRepository extends JpaRepository<ModuleSkill, Long> {

    @Query("select m from ModuleSkill m join fetch m.skill s where m.module.id = :moduleId order by s.name")
    List<ModuleSkill> findByModule(@Param("moduleId") Long moduleId);

    /** Runs immediately, so the replacement rows can be inserted in the same transaction. */
    @Modifying(flushAutomatically = true)
    @Query("delete from ModuleSkill m where m.module.id = :moduleId")
    void deleteByModule(@Param("moduleId") Long moduleId);

    boolean existsBySkillId(Long skillId);

    @Query("select m from ModuleSkill m join fetch m.skill s where s.active = true")
    List<ModuleSkill> findAllOfActiveSkills();

    /** What approved, unexpired training says about one person's skills. */
    @Query("""
            select new com.MyNicProject.hrms.repository.TrainingEvidence(s.id, s.name, s.category,
                                                                         m.levelTaught, m.module.name)
            from ModuleSkill m join m.skill s, TrainingRecord r
            where r.module = m.module
              and s.active = true
              and r.employee.employeeId = :employeeId
              and r.status = com.MyNicProject.hrms.entity.TrainingStatus.COMPLETED
              and r.approvalStatus = com.MyNicProject.hrms.entity.ApprovalStatus.APPROVED
              and (r.expiryDate is null or r.expiryDate >= :today)
            order by m.module.name, m.module.id
            """)
    List<TrainingEvidence> findEvidence(@Param("employeeId") String employeeId, @Param("today") LocalDate today);

    /** The same rule as {@link #findEvidence}, for everyone with one of these account states. */
    @Query("""
            select new com.MyNicProject.hrms.repository.EmployeeTrainingEvidence(
                r.employee.employeeId, s.id, s.name, s.category, m.levelTaught, m.module.name)
            from ModuleSkill m join m.skill s, TrainingRecord r
            where r.module = m.module
              and s.active = true
              and r.employee.accountStatus in :statuses
              and r.status = com.MyNicProject.hrms.entity.TrainingStatus.COMPLETED
              and r.approvalStatus = com.MyNicProject.hrms.entity.ApprovalStatus.APPROVED
              and (r.expiryDate is null or r.expiryDate >= :today)
            order by m.module.name, m.module.id
            """)
    List<EmployeeTrainingEvidence> findEvidenceByAccountStatuses(
            @Param("statuses") Collection<AccountStatus> statuses, @Param("today") LocalDate today);
}
