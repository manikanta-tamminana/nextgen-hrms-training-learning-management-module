package com.MyNicProject.hrms.repository;

import com.MyNicProject.hrms.entity.Instructor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InstructorRepository extends JpaRepository<Instructor, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    Optional<Instructor> findByNameIgnoreCase(String name);

    List<Instructor> findAllByOrderByNameAsc();
}
