package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Job roles, skills, what each job needs, and what each training module teaches. */
@Service
@RequiredArgsConstructor
@Transactional
public class SkillCatalogService {

    private final RecommendationRunRepository recommendationRuns;
    private final LearningRoadmapRepository roadmaps;
    private final JobRoleRepository jobRoles;
    private final SkillRepository skills;
    private final SkillRequirementRepository requirements;
    private final ModuleSkillRepository moduleSkills;
    private final EmployeeSkillRepository employeeSkills;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final TrainingModuleRepository modules;
    private final MandatoryTrainingRepository mandatoryTraining;

    // ---------------------------------------------------------- job roles

    @Transactional(readOnly = true)
    public List<JobRoleResponse> jobRoles() {
        return jobRoles.findAllByOrderByNameAsc().stream().map(JobRoleResponse::from).toList();
    }

    public JobRoleResponse createJobRole(NamedItemRequest request) {
        String name = request.name().trim();
        requireUnique(jobRoles.existsByNameIgnoreCase(name), "job role");
        JobRole role = new JobRole();
        apply(role, name, request);
        return JobRoleResponse.from(jobRoles.save(role));
    }

    public JobRoleResponse updateJobRole(Long id, NamedItemRequest request) {
        JobRole role = jobRole(id);
        String name = request.name().trim();
        requireUnique(jobRoles.existsByNameIgnoreCaseAndIdNot(name, id), "job role");
        apply(role, name, request);
        return JobRoleResponse.from(role);
    }

    public void deleteJobRole(Long id) {
        JobRole role = jobRole(id);
        requireUnused(employees.existsByJobRoleId(id) || requirements.existsByJobRoleId(id)
                        || mandatoryTraining.existsByJobRoleId(id),
                "Employees, skill requirements or training rules use this job role. Mark it inactive instead");
        jobRoles.delete(role);
    }

    private void apply(JobRole role, String name, NamedItemRequest request) {
        role.setName(name);
        role.setDescription(trimToNull(request.description()));
        role.setActive(request.active() == null || request.active());
    }

    // ---------------------------------------------------------- skills

    @Transactional(readOnly = true)
    public List<SkillResponse> skills() {
        return skills.findAllByOrderByNameAsc().stream().map(SkillResponse::from).toList();
    }

    public SkillResponse createSkill(SkillRequest request) {
        String name = request.name().trim();
        requireUnique(skills.existsByNameIgnoreCase(name), "skill");
        Skill skill = new Skill();
        apply(skill, name, request);
        return SkillResponse.from(skills.save(skill));
    }

    public SkillResponse updateSkill(Long id, SkillRequest request) {
        Skill skill = skill(id);
        String name = request.name().trim();
        requireUnique(skills.existsByNameIgnoreCaseAndIdNot(name, id), "skill");
        apply(skill, name, request);
        return SkillResponse.from(skill);
    }

    public void deleteSkill(Long id) {
        Skill skill = skill(id);
        requireUnused(requirements.existsBySkillId(id) || moduleSkills.existsBySkillId(id)
                        || employeeSkills.existsBySkillId(id),
                "Requirements, modules or employee ratings use this skill. Mark it inactive instead");
        requireUnused(recommendationRuns.mentionsSkill(id) || roadmaps.mentionsSkill(id),
                "Saved recommendations or roadmaps mention this skill. Mark it inactive instead");
        skills.delete(skill);
    }

    private void apply(Skill skill, String name, SkillRequest request) {
        skill.setName(name);
        skill.setCategory(trimToNull(request.category()));
        skill.setDescription(trimToNull(request.description()));
        skill.setActive(request.active() == null || request.active());
    }

    // ---------------------------------------------------------- requirements

    @Transactional(readOnly = true)
    public List<SkillRequirementResponse> requirements() {
        return requirements.findAllWithDetails().stream().map(SkillRequirementResponse::from).toList();
    }

    public SkillRequirementResponse createRequirement(SkillRequirementRequest request) {
        SkillRequirement requirement = new SkillRequirement();
        apply(requirement, request);
        return SkillRequirementResponse.from(requirements.save(requirement));
    }

    public SkillRequirementResponse updateRequirement(Long id, SkillRequirementRequest request) {
        SkillRequirement requirement = requirement(id);
        apply(requirement, request);
        return SkillRequirementResponse.from(requirement);
    }

    public void deleteRequirement(Long id) {
        requirements.delete(requirement(id));
    }

    private void apply(SkillRequirement requirement, SkillRequirementRequest request) {
        if (request.departmentId() == null && request.jobRoleId() == null) {
            throw ApiException.badRequest("Choose a department, a job role or both");
        }
        boolean duplicate = requirements.findBySkillId(request.skillId()).stream()
                .anyMatch(other -> !other.getId().equals(requirement.getId())
                        && Objects.equals(idOf(other.getDepartment()), request.departmentId())
                        && Objects.equals(idOf(other.getJobRole()), request.jobRoleId()));
        if (duplicate) {
            throw ApiException.conflict("This skill already has a requirement for that department and job role");
        }
        Skill skill = skill(request.skillId());
        boolean newSkill = requirement.getSkill() == null || !requirement.getSkill().getId().equals(skill.getId());
        if (newSkill && !skill.isActive()) {
            throw ApiException.badRequest("This skill is no longer in use");
        }
        Department department = request.departmentId() == null ? null
                : departments.findById(request.departmentId())
                .orElseThrow(() -> ApiException.badRequest("Unknown department"));
        JobRole role = request.jobRoleId() == null ? null
                : jobRoles.findById(request.jobRoleId())
                .orElseThrow(() -> ApiException.badRequest("Unknown job role"));
        requirement.setSkill(skill);
        requirement.setDepartment(department);
        requirement.setJobRole(role);
        requirement.setRequiredLevel(request.requiredLevel());
        requirement.setImportance(request.importance());
    }

    // ---------------------------------------------------------- module skills

    @Transactional(readOnly = true)
    public List<ModuleSkillResponse> moduleSkills(Long moduleId) {
        module(moduleId);
        return moduleSkills.findByModule(moduleId).stream().map(ModuleSkillResponse::from).toList();
    }

    public List<ModuleSkillResponse> replaceModuleSkills(Long moduleId, ModuleSkillsRequest request) {
        TrainingModule module = module(moduleId);
        Set<Long> seen = new HashSet<>();
        Set<Long> alreadyTaught = new HashSet<>();
        moduleSkills.findByModule(moduleId).forEach(link -> alreadyTaught.add(link.getSkill().getId()));
        List<ModuleSkill> replacement = request.skills().stream().map(item -> {
            if (!seen.add(item.skillId())) {
                throw ApiException.badRequest("Each skill can be listed only once");
            }
            Skill skill = skills.findById(item.skillId())
                    .orElseThrow(() -> ApiException.badRequest("Unknown skill"));
            if (!skill.isActive() && !alreadyTaught.contains(skill.getId())) {
                throw ApiException.badRequest("This skill is no longer in use");
            }
            ModuleSkill link = new ModuleSkill();
            link.setModule(module);
            link.setSkill(skill);
            link.setLevelTaught(item.level());
            return link;
        }).toList();
        moduleSkills.deleteByModule(moduleId);
        moduleSkills.saveAll(replacement);
        return replacement.stream().map(ModuleSkillResponse::from).toList();
    }

    // ---------------------------------------------------------- helpers

    private JobRole jobRole(Long id) {
        return jobRoles.findById(id).orElseThrow(() -> ApiException.notFound("Job role not found"));
    }

    private Skill skill(Long id) {
        return skills.findById(id).orElseThrow(() -> ApiException.notFound("Skill not found"));
    }

    private SkillRequirement requirement(Long id) {
        return requirements.findById(id).orElseThrow(() -> ApiException.notFound("Requirement not found"));
    }

    private TrainingModule module(Long id) {
        return modules.findById(id).orElseThrow(() -> ApiException.notFound("Training module not found"));
    }

    private static Long idOf(Department department) {
        return department == null ? null : department.getId();
    }

    private static Long idOf(JobRole role) {
        return role == null ? null : role.getId();
    }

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
