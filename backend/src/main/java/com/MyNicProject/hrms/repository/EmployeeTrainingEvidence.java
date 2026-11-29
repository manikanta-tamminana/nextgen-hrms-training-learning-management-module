package com.MyNicProject.hrms.repository;

/** {@link TrainingEvidence} together with whose it is, for loading many people at once. */
public record EmployeeTrainingEvidence(String employeeId, Long skillId, String skill, String category, int level,
                                       String module) {

    public TrainingEvidence evidence() {
        return new TrainingEvidence(skillId, skill, category, level, module);
    }
}
