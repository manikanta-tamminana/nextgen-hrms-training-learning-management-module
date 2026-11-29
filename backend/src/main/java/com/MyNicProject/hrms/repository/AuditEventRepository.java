package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.AuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long>, JpaSpecificationExecutor<AuditEvent> {

    @Override
    @EntityGraph(attributePaths = {"actor", "subject"})
    Page<AuditEvent> findAll(Specification<AuditEvent> specification, Pageable pageable);
}
