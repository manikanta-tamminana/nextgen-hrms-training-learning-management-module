package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.ModulePrerequisite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ModulePrerequisiteRepository extends JpaRepository<ModulePrerequisite, Long> {

    /**
     * Makes other writers wait until this transaction ends; reading continues. Without it,
     * two changes saved at the same moment could each pass the loop check and form a loop.
     */
    @Modifying
    @Query(value = "LOCK TABLE module_prerequisite IN SHARE ROW EXCLUSIVE MODE", nativeQuery = true)
    void lockAgainstOtherChanges();

    @Query("""
            select p from ModulePrerequisite p join fetch p.prerequisite r
            where p.module.id = :moduleId order by r.name, r.id
            """)
    List<ModulePrerequisite> findByModule(@Param("moduleId") Long moduleId);

    @Query("""
            select p from ModulePrerequisite p join fetch p.module join fetch p.prerequisite r
            order by r.name, r.id
            """)
    List<ModulePrerequisite> findAllWithModules();

    /** Runs immediately, so the replacement rows can be inserted in the same transaction. */
    @Modifying(flushAutomatically = true)
    @Query("delete from ModulePrerequisite p where p.module.id = :moduleId")
    void deleteByModule(@Param("moduleId") Long moduleId);

    boolean existsByPrerequisiteId(Long moduleId);
}
