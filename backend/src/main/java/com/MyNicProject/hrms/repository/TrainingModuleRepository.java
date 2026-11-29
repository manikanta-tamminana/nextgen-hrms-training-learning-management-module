package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.TrainingModule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TrainingModuleRepository extends JpaRepository<TrainingModule, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsByTypeId(Long typeId);

    Optional<TrainingModule> findByNameIgnoreCase(String name);

    @EntityGraph(attributePaths = "type")
    List<TrainingModule> findAllByOrderByNameAsc();
}
