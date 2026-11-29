package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reference data: departments, training types, instructors and training modules.
 * Items in use can not be deleted; types, instructors and modules can instead be
 * marked inactive, which hides them from new records and keeps history intact.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CatalogService {

    private final DepartmentRepository departments;
    private final TrainingTypeRepository types;
    private final InstructorRepository instructors;
    private final TrainingModuleRepository modules;
    private final EmployeeRepository employees;
    private final TrainingRecordRepository records;
    private final SkillRequirementRepository skillRequirements;
    private final MandatoryTrainingRepository mandatoryTraining;
    private final EnrollmentRepository enrollments;
    private final ModulePrerequisiteRepository prerequisites;
    private final RecommendationRepository recommendations;
    private final LearningRoadmapRepository roadmaps;

    // ---------------------------------------------------------- departments

    @Transactional(readOnly = true)
    public List<DepartmentResponse> departments() {
        return departments.findAllByOrderByNameAsc().stream().map(DepartmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<DepartmentOption> departmentOptions() {
        return departments.findAllByOrderByNameAsc().stream()
                .map(d -> new DepartmentOption(d.getId(), d.getName())).toList();
    }

    public DepartmentResponse createDepartment(NamedItemRequest request) {
        String name = request.name().trim();
        requireUnique(departments.existsByNameIgnoreCase(name), "department");
        Department department = new Department();
        department.setName(name);
        department.setDescription(trimToNull(request.description()));
        return DepartmentResponse.from(departments.save(department));
    }

    public DepartmentResponse updateDepartment(Long id, NamedItemRequest request) {
        Department department = departments.findById(id)
                .orElseThrow(() -> ApiException.notFound("Department not found"));
        String name = request.name().trim();
        requireUnique(departments.existsByNameIgnoreCaseAndIdNot(name, id), "department");
        department.setName(name);
        department.setDescription(trimToNull(request.description()));
        return DepartmentResponse.from(department);
    }

    public void deleteDepartment(Long id) {
        Department department = departments.findById(id)
                .orElseThrow(() -> ApiException.notFound("Department not found"));
        requireUnused(employees.existsByDepartmentId(id), "This department still has employees");
        requireUnused(skillRequirements.existsByDepartmentId(id), "Skill requirements still refer to this department");
        requireUnused(mandatoryTraining.existsByDepartmentId(id),
                "Mandatory training rules still refer to this department");
        departments.delete(department);
    }

    // ---------------------------------------------------------- training types

    @Transactional(readOnly = true)
    public List<TrainingTypeResponse> trainingTypes() {
        return types.findAllByOrderByNameAsc().stream().map(TrainingTypeResponse::from).toList();
    }

    public TrainingTypeResponse createTrainingType(NamedItemRequest request) {
        String name = request.name().trim();
        requireUnique(types.existsByNameIgnoreCase(name), "training type");
        TrainingType type = new TrainingType();
        apply(type, name, request);
        return TrainingTypeResponse.from(types.save(type));
    }

    public TrainingTypeResponse updateTrainingType(Long id, NamedItemRequest request) {
        TrainingType type = types.findById(id)
                .orElseThrow(() -> ApiException.notFound("Training type not found"));
        String name = request.name().trim();
        requireUnique(types.existsByNameIgnoreCaseAndIdNot(name, id), "training type");
        apply(type, name, request);
        return TrainingTypeResponse.from(type);
    }

    public void deleteTrainingType(Long id) {
        TrainingType type = types.findById(id)
                .orElseThrow(() -> ApiException.notFound("Training type not found"));
        requireUnused(modules.existsByTypeId(id), "Modules still use this training type. Mark it inactive instead");
        types.delete(type);
    }

    private void apply(TrainingType type, String name, NamedItemRequest request) {
        type.setName(name);
        type.setDescription(trimToNull(request.description()));
        type.setActive(request.active() == null || request.active());
    }

    // ---------------------------------------------------------- instructors

    @Transactional(readOnly = true)
    /** @param includeContact whether the caller may see instructors' email addresses */
    public List<InstructorResponse> instructors(boolean includeContact) {
        return instructors.findAllByOrderByNameAsc().stream()
                .map(InstructorResponse::from)
                .map(i -> includeContact ? i : i.withoutContact())
                .toList();
    }

    public InstructorResponse createInstructor(InstructorRequest request) {
        String name = request.name().trim();
        requireUnique(instructors.existsByNameIgnoreCase(name), "instructor");
        Instructor instructor = new Instructor();
        apply(instructor, name, request);
        return InstructorResponse.from(instructors.save(instructor));
    }

    public InstructorResponse updateInstructor(Long id, InstructorRequest request) {
        Instructor instructor = instructors.findById(id)
                .orElseThrow(() -> ApiException.notFound("Instructor not found"));
        String name = request.name().trim();
        requireUnique(instructors.existsByNameIgnoreCaseAndIdNot(name, id), "instructor");
        apply(instructor, name, request);
        return InstructorResponse.from(instructor);
    }

    public void deleteInstructor(Long id) {
        Instructor instructor = instructors.findById(id)
                .orElseThrow(() -> ApiException.notFound("Instructor not found"));
        requireUnused(records.existsByInstructorId(id),
                "Training records refer to this instructor. Mark them inactive instead");
        instructors.delete(instructor);
    }

    private void apply(Instructor instructor, String name, InstructorRequest request) {
        instructor.setName(name);
        instructor.setOrganization(trimToNull(request.organization()));
        instructor.setEmail(trimToNull(request.email()));
        instructor.setActive(request.active() == null || request.active());
    }

    // ---------------------------------------------------------- training modules

    @Transactional(readOnly = true)
    public List<TrainingModuleResponse> modules() {
        return modules.findAllByOrderByNameAsc().stream().map(TrainingModuleResponse::from).toList();
    }

    public TrainingModuleResponse createModule(TrainingModuleRequest request) {
        String name = request.name().trim();
        requireUnique(modules.existsByNameIgnoreCase(name), "training module");
        TrainingModule module = new TrainingModule();
        apply(module, name, request);
        return TrainingModuleResponse.from(modules.save(module));
    }

    public TrainingModuleResponse updateModule(Long id, TrainingModuleRequest request) {
        TrainingModule module = modules.findById(id)
                .orElseThrow(() -> ApiException.notFound("Training module not found"));
        String name = request.name().trim();
        requireUnique(modules.existsByNameIgnoreCaseAndIdNot(name, id), "training module");
        apply(module, name, request);
        return TrainingModuleResponse.from(module);
    }

    public void deleteModule(Long id) {
        TrainingModule module = modules.findById(id)
                .orElseThrow(() -> ApiException.notFound("Training module not found"));
        requireUnused(records.existsByModuleId(id),
                "Training records refer to this module. Mark it inactive instead");
        requireUnused(mandatoryTraining.existsByModuleId(id) || enrollments.existsByModuleId(id),
                "Rules or enrollments use this module. Mark it inactive instead");
        requireUnused(recommendations.existsByModuleId(id) || roadmaps.usesModule(id),
                "Saved recommendations or roadmaps mention this module. Mark it inactive instead");
        requireUnused(prerequisites.existsByPrerequisiteId(id),
                "Other courses require this one. Remove that prerequisite first, or mark this module inactive");
        modules.delete(module);
    }

    private void apply(TrainingModule module, String name, TrainingModuleRequest request) {
        TrainingType type = types.findById(request.typeId())
                .orElseThrow(() -> ApiException.badRequest("Unknown training type"));
        module.setName(name);
        module.setDescription(trimToNull(request.description()));
        module.setType(type);
        module.setActive(request.active() == null || request.active());
    }

    // ---------------------------------------------------------- helpers

    private static void requireUnique(boolean exists, String what) {
        if (exists) {
            throw ApiException.conflict("A " + what + " with this name already exists");
        }
    }

    private static void requireUnused(boolean used, String message) {
        if (used) {
            throw ApiException.conflict(message);
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
