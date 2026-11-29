package com.MyNicProject.hrms.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** "Take {@code prerequisite} before {@code module}." */
@Entity
@Table(name = "module_prerequisite")
@Getter
@Setter
public class ModulePrerequisite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "module_prerequisite_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "module_id", nullable = false)
    private TrainingModule module;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prerequisite_module_id", nullable = false)
    private TrainingModule prerequisite;

    public static ModulePrerequisite of(TrainingModule module, TrainingModule prerequisite) {
        ModulePrerequisite link = new ModulePrerequisite();
        link.module = module;
        link.prerequisite = prerequisite;
        return link;
    }
}
