package com.MyNicProject.hrms.learning;

import com.MyNicProject.hrms.ai.remote.AiContracts.Fact;
import com.MyNicProject.hrms.ai.remote.AiContracts.Finding;
import com.MyNicProject.hrms.dto.OrganisationGapResponse.DepartmentGap;
import com.MyNicProject.hrms.dto.OrganisationGapResponse.SkillTotal;
import com.MyNicProject.hrms.dto.WorkforceMetricsResponse;
import com.MyNicProject.hrms.dto.WorkforceMetricsResponse.Completion;
import com.MyNicProject.hrms.dto.WorkforceMetricsResponse.CourseImpact;
import com.MyNicProject.hrms.dto.WorkforceMetricsResponse.CourseShortfall;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns calculated metrics into sentences with identifiers, and draws fixed,
 * rule-based findings from them. Plain Java: this works without any model.
 */
public final class InsightRules {

    private static final int TOP = 5;
    /** Below this share of assessed skills, a high gap may only mean missing data. */
    private static final double LOW_COVERAGE = 60;

    private InsightRules() {
    }

    public record Result(List<Fact> facts, List<Finding> findings) {
    }

    public static Result from(WorkforceMetricsResponse metrics) {
        List<Fact> facts = new ArrayList<>();
        List<Finding> findings = new ArrayList<>();

        var totals = metrics.skillTotals();
        if (totals.averageScore() == null) {
            facts.add(new Fact("org.skills", "No skill requirements apply to any employee."));
            findings.add(new Finding("Set skill requirements",
                    "Without requirements there is nothing to compare people against.",
                    "Add requirements for job roles or departments.", List.of("org.skills")));
        } else {
            facts.add(new Fact("org.skills",
                    "Organisation: average skill gap score %s%% across %d scored employees; %s%% of required skills are assessed."
                            .formatted(number(totals.averageScore()), totals.employeesScored(),
                                    number(totals.coverage()))));
            if (totals.coverage() < LOW_COVERAGE) {
                findings.add(new Finding("Assess skills before drawing conclusions",
                        "Only part of the required skills has been assessed, and the rest count as level 0.",
                        "Ask reporting officers to verify skill levels, starting with essential skills.",
                        List.of("org.skills")));
            }
        }

        List<DepartmentGap> departments = metrics.departmentsByGap().stream()
                .filter(d -> d.averageScore() != null).limit(TOP).toList();
        for (int i = 0; i < departments.size(); i++) {
            DepartmentGap d = departments.get(i);
            facts.add(new Fact("department.gap." + (i + 1),
                    "%s: average skill gap score %s%% across %d scored employee(s); %s%% assessed.".formatted(
                            name(d.department()), number(d.averageScore()), d.employeesScored(),
                            number(d.coverage()))));
        }
        if (!departments.isEmpty() && departments.get(0).averageScore() > 0) {
            DepartmentGap top = departments.get(0);
            boolean unclear = top.coverage() < LOW_COVERAGE;
            findings.add(new Finding("Largest department gap: " + name(top.department()),
                    unclear
                            ? "This department has the highest gap score, but much of it has not been assessed."
                            : "This department has the highest gap score on assessed data.",
                    unclear ? "Verify skill levels in this department, then plan training."
                            : "Plan training for this department first.",
                    List.of("department.gap.1")));
        }

        List<SkillTotal> skills = metrics.prioritySkills().stream()
                .filter(s -> s.gapPoints() > 0).limit(TOP).toList();
        for (int i = 0; i < skills.size(); i++) {
            SkillTotal s = skills.get(i);
            facts.add(new Fact("skill.gap." + (i + 1),
                    "%s: %d weighted gap points; %d of %d people below the required level; %d not assessed."
                            .formatted(s.skill(), s.gapPoints(), s.employeesBelow(), s.employeesRequired(),
                                    s.employeesUnassessed())));
        }
        List<CourseImpact> impact = metrics.courseImpact().stream().limit(3).toList();
        for (int i = 0; i < impact.size(); i++) {
            CourseImpact c = impact.get(i);
            facts.add(new Fact("course.impact." + (i + 1),
                    "Course %s could close %d weighted gap points for %d employee(s).".formatted(
                            c.module(), c.gapPoints(), c.employeesHelped())));
        }
        if (!skills.isEmpty()) {
            List<String> cited = new ArrayList<>(List.of("skill.gap.1"));
            if (!impact.isEmpty()) {
                cited.add("course.impact.1");
            }
            findings.add(new Finding("Skill needing most attention: " + skills.get(0).skill(),
                    "It has the most weighted gap points.",
                    impact.isEmpty() ? "Find or create a course for it."
                            : "Consider offering " + impact.get(0).module()
                            + ", the course that could close the most gap points.",
                    cited));
        }

        List<CourseShortfall> shortfalls = metrics.skillsCoursesCannotClose().stream().limit(3).toList();
        for (int i = 0; i < shortfalls.size(); i++) {
            CourseShortfall s = shortfalls.get(i);
            facts.add(new Fact("course.missing." + (i + 1), s.bestCourseLevel() == null
                    ? "No offered course teaches %s; %d employee(s) are below the required level."
                    .formatted(s.skill(), s.employeesAffected())
                    : "Offered courses teach %s only up to level %d; %d employee(s) need more."
                    .formatted(s.skill(), s.bestCourseLevel(), s.employeesAffected())));
        }
        if (!shortfalls.isEmpty()) {
            findings.add(new Finding("Courses cannot close every gap",
                    "Some people cannot reach the required level with the courses offered.",
                    "Add or arrange a course for " + shortfalls.get(0).skill() + ".",
                    List.of("course.missing.1")));
        }

        var training = metrics.training();
        if (training.employeesWithMandatory() > 0) {
            facts.add(new Fact("training.mandatory",
                    "%d of %d employees with mandatory training have completed all of it (%s%%); %d of %d mandatory assignments are complete (%s%%); %d assigned courses are overdue."
                            .formatted(training.employeesCompliant(), training.employeesWithMandatory(),
                                    number(training.percentEmployeesCompliant()), training.mandatoryCompleted(),
                                    training.mandatoryAssignments(), number(training.percentMandatoryCompleted()),
                                    training.overdue())));
            if (training.employeesCompliant() < training.employeesWithMandatory()) {
                findings.add(new Finding("Mandatory training is incomplete",
                        "Not everyone has finished the training required of them.",
                        training.overdue() > 0 ? "Follow up on overdue courses first."
                                : "Remind employees of the due dates.",
                        List.of("training.mandatory")));
            }
        }
        List<Completion> low = training.modulesLowestFirst().stream()
                .filter(c -> c.percentCompleted() < 100).limit(3).toList();
        for (int i = 0; i < low.size(); i++) {
            Completion c = low.get(i);
            facts.add(new Fact("training.module." + (i + 1),
                    "Course %s: %d of %d assigned employees completed it (%s%%).".formatted(
                            c.name(), c.completed(), c.assigned(), number(c.percentCompleted()))));
        }
        if (!low.isEmpty()) {
            findings.add(new Finding("Lowest completion: " + low.get(0).name(),
                    "This assigned course has the lowest completion rate.",
                    "Ask what is preventing completion and adjust dates or sessions.",
                    List.of("training.module.1")));
        }
        return new Result(facts, findings);
    }

    private static String name(String department) {
        return department == null ? "No department" : department;
    }

    private static String number(Double value) {
        return RecommendationRanker.plain(value);
    }
}
