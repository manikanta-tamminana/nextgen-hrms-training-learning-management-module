package com.MyNicProject.hrms.dto;

import java.util.List;

/**
 * Skill gaps across active employees and those without a login. All scores and
 * coverage figures run from 0 to 100 and are null when there is nothing to measure.
 *
 * @param departments highest average score first
 * @param skills      most gap points first
 * @param employees   highest score first; only people who have requirements
 */
public record OrganisationGapResponse(Totals totals, List<DepartmentGap> departments, List<SkillTotal> skills,
                                      List<Person> employees) {

    /** @param averageScore the mean of the scored employees' scores */
    public record Totals(int employees, int employeesScored, int employeesWithoutRequirements,
                         Double averageScore, Double coverage) {
    }

    public record DepartmentGap(Long departmentId, String department, int employees, int employeesScored,
                                int employeesWithoutRequirements, Double averageScore, Double coverage) {
    }

    /**
     * @param employeesRequired   people this skill is required of
     * @param employeesBelow      of those, people below the required level
     * @param employeesUnassessed of those, people with no verified level or approved training
     */
    public record SkillTotal(Long skillId, String skill, String category, int employeesRequired,
                             int employeesBelow, int employeesUnassessed, int gapPoints, Double coverage) {
    }

    public record Person(String employeeId, String name, String department, String jobRole, double score,
                         int gapPoints, int skillsBelow, Double coverage) {
    }
}
