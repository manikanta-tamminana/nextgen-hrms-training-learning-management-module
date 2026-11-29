package com.MyNicProject.hrms.ai.tool;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.AssignmentStatus;
import com.MyNicProject.hrms.entity.ReviewStatus;
import com.MyNicProject.hrms.learning.CourseState;
import com.MyNicProject.hrms.learning.Readiness;
import com.MyNicProject.hrms.entity.DisplayStatus;
import com.MyNicProject.hrms.entity.SkillEvidence;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.CatalogService;
import com.MyNicProject.hrms.service.DashboardService;
import com.MyNicProject.hrms.service.EmployeeService;
import com.MyNicProject.hrms.service.ModulePrerequisiteService;
import com.MyNicProject.hrms.service.RecommendationService;
import com.MyNicProject.hrms.service.RoadmapService;
import com.MyNicProject.hrms.service.WorkforceMetricsService;
import com.MyNicProject.hrms.service.SkillCatalogService;
import com.MyNicProject.hrms.service.SkillGapService;
import com.MyNicProject.hrms.service.TrainingAssignmentService;
import com.MyNicProject.hrms.service.TrainingRecordService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

/**
 * Every piece of data the assistant can see passes through here. Each tool calls
 * the same service the web screens use, so the same permission rules apply. All
 * tools are read-only and there is no query language: the model cannot run SQL
 * or change anything.
 *
 * <p>Results are trimmed on purpose: no passwords, file paths, remarks or
 * certificate numbers are sent to a model provider. Skill, plan and organisation
 * figures carry no employee names, and every percentage is calculated here so a
 * model never has to.
 */
@Component
public class HrmsToolbox {

    private static final int DEFAULT_ROWS = 10;
    private static final int MAX_ROWS = 25;

    private final List<ToolDefinition> tools;
    private final TrainingRecordService records;
    private final DashboardService dashboard;
    private final CatalogService catalog;
    private final EmployeeService employees;

    private final SkillGapService gaps;
    private final SkillCatalogService skills;
    private final TrainingAssignmentService assignments;
    private final ModulePrerequisiteService prerequisites;
    private final RecommendationService recommendations;
    private final RoadmapService roadmaps;
    private final WorkforceMetricsService workforce;

    public HrmsToolbox(TrainingRecordService records, DashboardService dashboard,
                       CatalogService catalog, EmployeeService employees, SkillGapService gaps,
                       SkillCatalogService skills, TrainingAssignmentService assignments,
                       ModulePrerequisiteService prerequisites, RecommendationService recommendations,
                       RoadmapService roadmaps, WorkforceMetricsService workforce) {
        this.recommendations = recommendations;
        this.roadmaps = roadmaps;
        this.workforce = workforce;
        this.prerequisites = prerequisites;
        this.gaps = gaps;
        this.skills = skills;
        this.assignments = assignments;
        this.records = records;
        this.dashboard = dashboard;
        this.catalog = catalog;
        this.employees = employees;
        this.tools = List.of(
                tool("get_training_summary",
                        "Count training records by status. Use for questions about how many records exist.",
                        Map.of(), List.of(), false, this::summary),
                tool("search_training_records",
                        "List training records, optionally filtered. Employees only ever receive their own.",
                        Map.of(
                                "status", choice("Filter by status", names(DisplayStatus.values())),
                                "employee", string("Part of an employee name or ID"),
                                "module", string("Part of a training module name"),
                                "limit", integer("Rows to return, at most " + MAX_ROWS)),
                        List.of(), false, this::searchRecords),
                tool("get_training_record",
                        "Get one training record and its current status by record number.",
                        Map.of("record_id", integer("The record number")), List.of("record_id"),
                        false, this::record),
                tool("list_training_modules",
                        "List the training modules with their type, description and the courses advised "
                                + "to be taken first. That order is advice, not a condition for enrolling.",
                        Map.of("query", string("Part of a module name or type")), List.of(),
                        false, this::modules),
                tool("list_reference_data", "List departments, training types or instructors.",
                        Map.of("kind", choice("Which list",
                                List.of("departments", "training_types", "instructors"))),
                        List.of("kind"), false, this::referenceData),
                tool("search_employees", "Find employees in the directory (reporting officers only).",
                        Map.of("query", string("Part of a name or employee ID"),
                                "limit", integer("Rows to return, at most " + MAX_ROWS)),
                        List.of(), true, this::searchEmployees),
                tool("get_skill_gaps",
                        "Required skills, current levels, gaps and the gap score of one person. "
                                + "Without employee_id it is the signed-in user; only reporting officers may "
                                + "name someone else.",
                        Map.of("employee_id", string("Exact employee ID")), List.of(), false, this::skillGaps),
                tool("get_training_plan",
                        "Mandatory and enrolled courses of one person, with status and due date. "
                                + "Without employee_id it is the signed-in user.",
                        Map.of("employee_id", string("Exact employee ID")), List.of(), false, this::trainingPlan),
                tool("get_organisation_skill_gaps",
                        "Gap scores by department and gap totals by skill, with assessment coverage "
                                + "(reporting officers only). A higher score means a larger gap.",
                        Map.of(), List.of(), true, this::organisationGaps),
                tool("get_training_compliance",
                        "Completion of mandatory and assigned training, by module (lowest completion first) "
                                + "and by department (reporting officers only).",
                        Map.of(), List.of(), true, this::compliance),
                tool("list_skill_requirements",
                        "The skill levels required of job roles and departments (reporting officers only).",
                        Map.of("job_role", string("Part of a job role name")), List.of(), true,
                        this::requirements),
                tool("get_recommendations",
                        "The saved course recommendations of one person, ranked, with the reason for each. "
                                + "Without employee_id it is the signed-in user. This does not create new ones.",
                        Map.of("employee_id", string("Exact employee ID")), List.of(), false,
                        this::savedRecommendations),
                tool("get_learning_roadmap",
                        "The saved learning roadmap of one person with today's progress. "
                                + "Without employee_id it is the signed-in user.",
                        Map.of("employee_id", string("Exact employee ID")), List.of(), false, this::roadmap),
                tool("get_workforce_statistics",
                        "Employee numbers by account state and department, courses that would close the most "
                                + "skill gap, and skills no course can close (reporting officers only).",
                        Map.of(), List.of(), true, this::workforceStatistics),
                tool("find_employees_needing_skill",
                        "Employees below the required level of one skill (reporting officers only).",
                        Map.of("skill", string("Skill name or part of it")), List.of("skill"), true,
                        this::employeesNeeding),
                tool("get_help", "Step-by-step instructions for using this HRMS.",
                        Map.of("topic", choice("Help topic", names(HelpTopic.values()))), List.of("topic"),
                        false, this::help));
    }

    public ToolSession sessionFor(CurrentUser user) {
        return new ToolSession(user, tools);
    }

    // ---------------------------------------------------------- handlers

    private Object summary(CurrentUser user, ToolArguments arguments) {
        Map<DisplayStatus, Long> counts = dashboard.statusCounts(user);
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new Summary(scope(user), total, counts);
    }

    private Object searchRecords(CurrentUser user, ToolArguments arguments) {
        TrainingRecordFilter filter = TrainingRecordFilter.builder()
                .status(arguments.option("status", DisplayStatus.class))
                .employeeQuery(arguments.text("employee"))
                .moduleQuery(arguments.text("module"))
                .build();
        var page = records.search(user, filter,
                TrainingRecordService.pageRequest(0, rows(arguments), "createdAt", "desc"));
        List<RecordSummary> items = page.items().stream().map(RecordSummary::from).toList();
        return new RecordList(scope(user), page.totalElements(), items);
    }

    private Object record(CurrentUser user, ToolArguments arguments) {
        Long id = arguments.number("record_id");
        if (id == null) {
            throw new IllegalArgumentException("'record_id' is required");
        }
        return RecordSummary.from(records.get(user, id));
    }

    private Object modules(CurrentUser user, ToolArguments arguments) {
        String query = arguments.text("query");
        String needle = query == null ? "" : query.toLowerCase(Locale.ROOT);
        Map<Long, List<String>> advised = prerequisites.namesByModule();
        return catalog.modules().stream()
                .filter(TrainingModuleResponse::active)
                .filter(m -> (m.name() + " " + m.type()).toLowerCase(Locale.ROOT).contains(needle))
                .map(m -> new ModuleSummary(m.name(), m.type(), m.description(),
                        advised.getOrDefault(m.id(), List.of())))
                .toList();
    }

    private Object referenceData(CurrentUser user, ToolArguments arguments) {
        String kind = Objects.requireNonNullElse(arguments.text("kind"), "");
        return switch (kind) {
            case "departments" -> catalog.departments().stream().map(DepartmentResponse::name).toList();
            case "training_types" -> catalog.trainingTypes().stream()
                    .filter(TrainingTypeResponse::active).map(TrainingTypeResponse::name).toList();
            // Email addresses are left out.
            case "instructors" -> catalog.instructors(false).stream()
                    .filter(InstructorResponse::active).map(InstructorResponse::name).toList();
            default -> throw new IllegalArgumentException(
                    "'kind' must be departments, training_types or instructors");
        };
    }

    private Object searchEmployees(CurrentUser user, ToolArguments arguments) {
        var page = employees.search(arguments.text("query"), null, null, null,
                PageRequest.of(0, rows(arguments), Sort.by("name")));
        List<EmployeeSummary> items = page.items().stream()
                .map(e -> new EmployeeSummary(e.employeeId(), e.name(), e.department(),
                        e.accountStatus().name()))
                .toList();
        return new EmployeeList(page.totalElements(), items);
    }

    private Object help(CurrentUser user, ToolArguments arguments) {
        HelpTopic topic = arguments.option("topic", HelpTopic.class);
        if (topic == null) {
            throw new IllegalArgumentException("'topic' is required");
        }
        return topic.article();
    }

    private Object skillGaps(CurrentUser user, ToolArguments arguments) {
        String employeeId = subject(user, arguments);
        var report = gaps.forEmployee(user, employeeId);
        List<GapLine> lines = report.skills().stream()
                .map(g -> new GapLine(g.skill(), g.requiredLevel(), g.currentLevel(), g.gap(),
                        importance(g.importance()), g.evidence(), g.explanation()))
                .toList();
        return new GapReport(whose(user, employeeId), report.jobRole(), report.summary().score(),
                report.summary().coverage(), report.summary().explanation(), lines);
    }

    private Object trainingPlan(CurrentUser user, ToolArguments arguments) {
        String employeeId = subject(user, arguments);
        List<PlanLine> lines = assignments.plan(user, employeeId).items().stream()
                .map(l -> new PlanLine(l.module(), l.status(), l.dueDate(), l.mandatory(), l.expiredOn()))
                .toList();
        return new Plan(whose(user, employeeId), lines);
    }

    private Object organisationGaps(CurrentUser user, ToolArguments arguments) {
        var all = gaps.organisation(user, null, null);
        return new OrganisationGaps(all.totals(), all.departments(), all.skills());
    }

    private Object compliance(CurrentUser user, ToolArguments arguments) {
        var all = assignments.compliance();
        List<Rate> modules = all.byModule().stream()
                .map(HrmsToolbox::rate)
                .sorted(Comparator.comparingDouble(Rate::percentCompleted)
                        .thenComparing(Comparator.comparingLong(Rate::assigned).reversed())
                        .thenComparing(Rate::name))
                .toList();
        return new Compliance(all.employeesWithMandatory(), all.employeesCompliant(),
                percent(all.employeesCompliant(), all.employeesWithMandatory()),
                all.mandatoryAssignments(), all.mandatoryCompleted(),
                percent(all.mandatoryCompleted(), all.mandatoryAssignments()), all.overdue(), modules,
                all.byDepartment().stream().map(HrmsToolbox::rate).toList());
    }

    private Object requirements(CurrentUser user, ToolArguments arguments) {
        String query = arguments.text("job_role");
        String needle = query == null ? "" : query.toLowerCase(Locale.ROOT);
        return skills.requirements().stream()
                .filter(r -> needle.isEmpty()
                        || r.jobRole() != null && r.jobRole().toLowerCase(Locale.ROOT).contains(needle))
                .map(r -> new Requirement(r.skill(), r.department(), r.jobRole(), r.requiredLevel(),
                        importance(r.importance())))
                .toList();
    }

    private Object savedRecommendations(CurrentUser user, ToolArguments arguments) {
        String employeeId = subject(user, arguments);
        var run = recommendations.latest(user, employeeId);
        List<Suggested> courses = run.recommendations().stream()
                .map(r -> new Suggested(r.rank(), r.module(), r.score(), r.readiness(), r.requiresFirst(),
                        r.explanation(), r.status()))
                .toList();
        return new Suggestions(whose(user, employeeId), run.createdAt().toLocalDate(), run.outdated(),
                run.summary(), courses);
    }

    private Object roadmap(CurrentUser user, ToolArguments arguments) {
        String employeeId = subject(user, arguments);
        var plan = roadmaps.latest(user, employeeId);
        List<PlanStep> steps = plan.steps().stream()
                .map(s -> new PlanStep(s.step(), s.module(), s.progress(), s.milestone()))
                .toList();
        return new Roadmap(whose(user, employeeId), plan.createdAt().toLocalDate(), plan.status(),
                plan.overview(), plan.currentScore(), plan.completedSteps(), steps);
    }

    private Object workforceStatistics(CurrentUser user, ToolArguments arguments) {
        var metrics = workforce.metrics(user);
        return new WorkforceStatistics(metrics.employeesByStatus(),
                metrics.departmentsByGap().stream()
                        .map(d -> new DepartmentSize(d.department(), d.employees()))
                        .toList(),
                metrics.courseImpact().stream().limit(MAX_ROWS).toList(), metrics.skillsCoursesCannotClose());
    }

    private Object employeesNeeding(CurrentUser user, ToolArguments arguments) {
        String name = arguments.text("skill");
        if (name == null) {
            throw new IllegalArgumentException("'skill' is required");
        }
        String needle = name.toLowerCase(Locale.ROOT);
        List<SkillResponse> matches = skills.skills().stream()
                .filter(s -> s.name().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
        SkillResponse skill = matches.stream().filter(s -> s.name().equalsIgnoreCase(name)).findFirst()
                .orElseGet(() -> {
                    if (matches.size() != 1) {
                        throw new IllegalArgumentException(matches.isEmpty()
                                ? "No skill has that name"
                                : "Several skills match: " + String.join(", ",
                                matches.stream().map(SkillResponse::name).toList()));
                    }
                    return matches.get(0);
                });
        var page = gaps.candidates(user, skill.id(), false, 0, MAX_ROWS);
        return new SkillNeed(skill.name(), page.totalElements(), page.items().stream()
                .map(c -> new Needing(c.employeeId(), c.department(), c.requiredLevel(), c.currentLevel(),
                        c.evidence()))
                .toList());
    }

    // ---------------------------------------------------------- helpers

    private static String subject(CurrentUser user, ToolArguments arguments) {
        String requested = arguments.text("employee_id");
        return requested == null ? user.employeeId() : requested;
    }

    private static String whose(CurrentUser user, String employeeId) {
        return user.employeeId().equals(employeeId) ? "your own" : "employee " + employeeId;
    }

    private static String importance(int importance) {
        return switch (importance) {
            case 3 -> "essential";
            case 2 -> "important";
            default -> "useful";
        };
    }

    /** One decimal place, or null when there is nothing to divide by. */
    private static Double percent(long part, long whole) {
        return whole == 0 ? null : Math.round(part * 1000.0 / whole) / 10.0;
    }

    private static Rate rate(ComplianceResponse.Group group) {
        // Groups exist only where something was assigned.
        return new Rate(group.name(), group.assigned(), group.completed(),
                percent(group.completed(), group.assigned()), group.overdue());
    }

    private static int rows(ToolArguments arguments) {
        Long requested = arguments.number("limit");
        return requested == null ? DEFAULT_ROWS : (int) Math.clamp(requested, 1, MAX_ROWS);
    }

    private static String scope(CurrentUser user) {
        return user.isAdmin() ? "all employees" : "your own records";
    }

    private static ToolDefinition tool(String name, String description, Map<String, Object> properties,
                                       List<String> required, boolean adminOnly,
                                       java.util.function.BiFunction<CurrentUser, ToolArguments, Object> handler) {
        return new ToolDefinition(name, description, properties, required, adminOnly, handler);
    }

    private static Map<String, Object> string(String description) {
        return Map.of("type", "string", "description", description);
    }

    private static Map<String, Object> integer(String description) {
        return Map.of("type", "integer", "description", description);
    }

    private static Map<String, Object> choice(String description, List<String> values) {
        return Map.of("type", "string", "description", description, "enum", values);
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }

    // ---------------------------------------------------------- result shapes

    public record Summary(String scope, long totalRecords, Map<DisplayStatus, Long> byStatus) {
    }

    public record RecordList(String scope, long totalMatches, List<RecordSummary> records) {
    }

    public record RecordSummary(long recordId, String employeeId, String employeeName, String department,
                                String module, String trainingType, String instructor, DisplayStatus status,
                                LocalDate issueDate, LocalDate expiryDate) {

        static RecordSummary from(TrainingRecordResponse r) {
            return new RecordSummary(r.id(), r.employeeId(), r.employeeName(), r.department(), r.moduleName(),
                    r.trainingType(), r.instructorName(), r.displayStatus(), r.issueDate(), r.expiryDate());
        }
    }

    public record ModuleSummary(String name, String trainingType, String description,
                                List<String> advisedFirst) {
    }

    public record EmployeeList(long totalMatches, List<EmployeeSummary> employees) {
    }

    public record EmployeeSummary(String employeeId, String name, String department, String accountStatus) {
    }

    public record GapReport(String whose, String jobRole, Double gapScore, Double coverage, String explanation,
                            List<GapLine> skills) {
    }

    public record GapLine(String skill, int requiredLevel, int currentLevel, int gap, String importance,
                          SkillEvidence assessment, String explanation) {
    }

    public record Plan(String whose, List<PlanLine> courses) {
    }

    public record PlanLine(String module, AssignmentStatus status, LocalDate dueDate, boolean mandatory,
                           LocalDate expiredOn) {
    }

    public record OrganisationGaps(OrganisationGapResponse.Totals totals,
                                   List<OrganisationGapResponse.DepartmentGap> departments,
                                   List<OrganisationGapResponse.SkillTotal> skills) {
    }

    public record Compliance(long employeesWithMandatory, long employeesCompliant, Double percentEmployeesCompliant,
                             long mandatoryAssignments, long mandatoryCompleted, Double percentMandatoryCompleted,
                             long overdue, List<Rate> modulesLowestFirst, List<Rate> departments) {
    }

    public record Rate(String name, long assigned, long completed, Double percentCompleted, long overdue) {
    }

    public record Requirement(String skill, String department, String jobRole, int requiredLevel,
                              String importance) {
    }

    public record Suggestions(String whose, LocalDate generatedOn, boolean outdated, String summary,
                              List<Suggested> courses) {
    }

    public record Suggested(int rank, String module, double score, Readiness readiness, List<String> advisedFirst,
                            String reason, ReviewStatus review) {
    }

    public record Roadmap(String whose, LocalDate generatedOn, ReviewStatus review, String overview,
                          Double currentGapScore, int completedSteps, List<PlanStep> steps) {
    }

    public record PlanStep(int step, String module, CourseState progress, String milestone) {
    }

    public record WorkforceStatistics(Map<AccountStatus, Long> employeesByAccountState,
                                      List<DepartmentSize> departments,
                                      List<WorkforceMetricsResponse.CourseImpact> coursesByGapPointsClosed,
                                      List<WorkforceMetricsResponse.CourseShortfall> skillsCoursesCannotClose) {
    }

    public record DepartmentSize(String department, int employees) {
    }

    public record SkillNeed(String skill, long totalNeeding, List<Needing> employees) {
    }

    public record Needing(String employeeId, String department, int requiredLevel, int currentLevel,
                          SkillEvidence assessment) {
    }
}
