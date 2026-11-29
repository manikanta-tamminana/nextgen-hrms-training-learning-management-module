package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.entity.AuditedType;
import com.MyNicProject.hrms.entity.AuditAction;
import com.MyNicProject.hrms.dto.PrerequisiteResponse;
import com.MyNicProject.hrms.dto.PrerequisitesRequest;
import com.MyNicProject.hrms.entity.ModulePrerequisite;
import com.MyNicProject.hrms.entity.TrainingModule;
import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.repository.ModulePrerequisiteRepository;
import com.MyNicProject.hrms.repository.TrainingModuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Which courses are advised before which. This guides people and later planning;
 * enrollment and mandatory training do not depend on it.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ModulePrerequisiteService {

    private final ModulePrerequisiteRepository prerequisites;
    private final TrainingModuleRepository modules;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<PrerequisiteResponse> list(Long moduleId) {
        module(moduleId);
        return prerequisites.findByModule(moduleId).stream()
                .map(link -> PrerequisiteResponse.from(link.getPrerequisite()))
                .toList();
    }

    /** For every module that has any: the names of the modules advised before it. */
    @Transactional(readOnly = true)
    public Map<Long, List<String>> namesByModule() {
        return prerequisites.findAllWithModules().stream()
                .collect(Collectors.groupingBy(link -> link.getModule().getId(),
                        Collectors.mapping(link -> link.getPrerequisite().getName(), Collectors.toList())));
    }

    public List<PrerequisiteResponse> replace(CurrentUser officer, Long moduleId, PrerequisitesRequest request) {
        // First, so that the links read below cannot change before this change is saved.
        prerequisites.lockAgainstOtherChanges();
        TrainingModule module = module(moduleId);
        Set<Long> proposed = new LinkedHashSet<>(request.moduleIds());
        if (proposed.size() != request.moduleIds().size()) {
            throw ApiException.badRequest("Each course can be listed only once");
        }
        if (proposed.contains(moduleId)) {
            throw ApiException.badRequest("A course cannot require itself");
        }
        List<ModulePrerequisite> all = prerequisites.findAllWithModules();
        Set<Long> alreadyRequired = all.stream()
                .filter(link -> link.getModule().getId().equals(moduleId))
                .map(link -> link.getPrerequisite().getId())
                .collect(Collectors.toSet());
        List<TrainingModule> required = proposed.stream().map(id -> {
            TrainingModule other = modules.findById(id)
                    .orElseThrow(() -> ApiException.badRequest("Unknown training module"));
            if (!other.isActive() && !alreadyRequired.contains(id)) {
                throw ApiException.badRequest("This training module is no longer offered");
            }
            return other;
        }).toList();

        Map<Long, Set<Long>> requires = all.stream()
                .collect(Collectors.groupingBy(link -> link.getModule().getId(),
                        Collectors.mapping(link -> link.getPrerequisite().getId(), Collectors.toSet())));
        PrerequisiteGraph.loop(requires, moduleId, proposed).ifPresent(loop -> {
            throw ApiException.conflict("That would create a loop: " + loop.stream()
                    .map(id -> modules.findById(id).orElseThrow().getName())
                    .collect(Collectors.joining(" requires ")));
        });

        prerequisites.deleteByModule(moduleId);
        prerequisites.saveAll(required.stream().map(other -> ModulePrerequisite.of(module, other)).toList());
        audit.record(officer.employeeId(), AuditAction.PREREQUISITES_CHANGED, AuditedType.TRAINING_MODULE,
                moduleId, null, "module=" + module.getName() + "; advised first="
                        + required.stream().map(TrainingModule::getName).collect(Collectors.joining(", ")));
        return required.stream()
                .sorted(Comparator.comparing(TrainingModule::getName).thenComparing(TrainingModule::getId))
                .map(PrerequisiteResponse::from)
                .toList();
    }

    private TrainingModule module(Long id) {
        return modules.findById(id).orElseThrow(() -> ApiException.notFound("Training module not found"));
    }
}
