package com.MyNicProject.hrms.ai.tool;

import com.MyNicProject.hrms.dto.*;
import com.MyNicProject.hrms.entity.DisplayStatus;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.CatalogService;
import com.MyNicProject.hrms.service.DashboardService;
import com.MyNicProject.hrms.service.EmployeeService;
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
 * certificate numbers are sent to a model provider.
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

    public HrmsToolbox(TrainingRecordService records, DashboardService dashboard,
                       CatalogService catalog, EmployeeService employees) {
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
                tool("list_training_modules", "List the training modules and their types.",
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
        return catalog.modules().stream()
                .filter(TrainingModuleResponse::active)
                .filter(m -> (m.name() + " " + m.type()).toLowerCase(Locale.ROOT).contains(needle))
                .map(m -> new ModuleSummary(m.name(), m.type()))
                .toList();
    }

    private Object referenceData(CurrentUser user, ToolArguments arguments) {
        String kind = Objects.requireNonNullElse(arguments.text("kind"), "");
        return switch (kind) {
            case "departments" -> catalog.departments().stream().map(DepartmentResponse::name).toList();
            case "training_types" -> catalog.trainingTypes().stream()
                    .filter(TrainingTypeResponse::active).map(TrainingTypeResponse::name).toList();
            // Email addresses are left out.
            case "instructors" -> catalog.instructors().stream()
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

    // ---------------------------------------------------------- helpers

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

    public record ModuleSummary(String name, String trainingType) {
    }

    public record EmployeeList(long totalMatches, List<EmployeeSummary> employees) {
    }

    public record EmployeeSummary(String employeeId, String name, String department, String accountStatus) {
    }
}
