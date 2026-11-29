package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.TrainingType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrainingTypeRepository extends JpaRepository<TrainingType, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<TrainingType> findAllByOrderByNameAsc();
}
