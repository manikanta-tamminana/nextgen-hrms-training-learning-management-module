package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.AccountStatus;

import java.util.List;
import java.util.Map;

/**
 * Calculated figures about the workforce. No model is involved. Skill figures cover
 * active employees and those without a login; percentages run from 0 to 100.
 */
public record WorkforceMetricsResponse(
        Map<AccountStatus, Long> employeesByStatus,
        OrganisationGapResponse.Totals skillTotals,
        List<OrganisationGapResponse.DepartmentGap> departmentsByGap,
        List<OrganisationGapResponse.DepartmentGap> departmentsByLowestCoverage,
        List<OrganisationGapResponse.SkillTotal> prioritySkills,
        List<SkillDistribution> skillDistribution,
        List<CourseImpact> courseImpact,
        List<CourseShortfall> skillsCoursesCannotClose,
        Training training,
        List<FollowUp> trainingFollowUp,
        List<String> notes) {

    /** @param atLevel number of people at each current level, index 0 to 5 */
    public record SkillDistribution(Long skillId, String skill, int employeesRequired, List<Integer> atLevel) {
    }

    /** @param gapPoints what would be closed if everyone it helps completed the course */
    public record CourseImpact(Long moduleId, String module, int gapPoints, int employeesHelped) {
    }

    /**
     * @param employeesAffected people whose gap no offered course can close further
     * @param bestCourseLevel   highest level an offered course teaches, or null if none teaches it
     */
    public record CourseShortfall(Long skillId, String skill, int employeesAffected, Integer bestCourseLevel) {
    }

    public record Training(long employeesWithMandatory, long employeesCompliant, Double percentEmployeesCompliant,
                           long mandatoryAssignments, long mandatoryCompleted, Double percentMandatoryCompleted,
                           long overdue, List<Completion> modulesLowestFirst, List<Completion> departments) {
    }

    public record Completion(String name, long assigned, long completed, Double percentCompleted, long overdue) {
    }

    /**
     * Officer verifications recorded after a certificate was issued, compared with the
     * level the course teaches. A hint about effectiveness, not proof of cause.
     */
    public record FollowUp(Long moduleId, String module, int approvedCompletions, int verifiedAfterwards,
                           int confirmedAtTaughtLevel) {
    }
}
