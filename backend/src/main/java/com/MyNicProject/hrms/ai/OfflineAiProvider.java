package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.tool.HelpTopic;
import com.MyNicProject.hrms.ai.tool.HrmsToolbox.*;
import com.MyNicProject.hrms.ai.tool.ToolOutcome;
import com.MyNicProject.hrms.ai.tool.ToolSession;
import com.MyNicProject.hrms.dto.OrganisationGapResponse;
import com.MyNicProject.hrms.entity.AssignmentStatus;
import com.MyNicProject.hrms.entity.DisplayStatus;
import com.MyNicProject.hrms.entity.ReviewStatus;
import com.MyNicProject.hrms.entity.SkillEvidence;
import com.MyNicProject.hrms.learning.CourseState;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Keyword matching, not artificial intelligence. It keeps the common questions
 * answerable when no model is configured or the provider is down. It uses the
 * same permission-checked tools as the model.
 */
@Component
public class OfflineAiProvider implements AiProvider {

    private static final Pattern RECORD_NUMBER =
            Pattern.compile("(?:record\\s*(?:number|no\\.?|id)?\\s*#?|#)\\s*(\\d{1,12})");
    /** "of E-101" or "for EMP002": an identifier with at least one digit. */
    private static final Pattern NAMED_EMPLOYEE =
            Pattern.compile("(?i)\\b(?:of|for)\\s+(?:employee\\s+)?([a-z][a-z0-9-]*\\d[a-z0-9-]*)\\b");
    private static final Pattern RECOMMENDATION = Pattern.compile("recommend|suggest");
    private static final Pattern ROADMAP = Pattern.compile("road ?map|learning (?:plan|path)");
    private static final Pattern WHO_NEEDS = Pattern.compile("(?:who|which employees?|which people).*\\bneed");
    private static final Pattern COURSE_PRIORITY = Pattern.compile(
            "(?:modules?|courses?|training).*(?:priorit|address|largest.*gap|most.*gap)|priorit.*(?:modules?|courses?)");
    private static final Pattern NEXT_COURSE =
            Pattern.compile("should i (?:complete|take|do|attend|study|learn)|(?:my )?next (?:course|training|module)");
    private static final Pattern SKILLS = Pattern.compile("skill|competenc|\\bgaps?\\b");
    private static final Pattern COMPLIANCE = Pattern.compile(
            "mandatory|overdue|completion|compliant|compliance (?:rate|figure|report)|percent\\w* .*complet");
    private static final Pattern ABOUT_ME = Pattern.compile("\\b(?:my|i)\\b");
    private static final Pattern ABOUT_EVERYONE = Pattern.compile(
            "department|organi[sz]ation|workforce|everyone|employees|which skills|which training|which modules|"
                    + "attention|\\bmost\\b|coverage");
    /** Questions that need analysis this mode does not do. Listing records instead would mislead. */
    private static final Pattern ANALYSIS = Pattern.compile(
            "\\b(?:why|percentage|percent|rates?|largest|biggest|highest|lowest|least|compare|trend|average|"
                    + "best|worst|most(?! recent))\\b");
    private static final String RECORD_EXAMPLES = """
            - How many training records are there?
            - Show me the available training modules.
            - How do I create a training record?
            - What is the status of record 12?""";
    private static final String OWN_EXAMPLES = """
            - What are my biggest skill gaps?
            - What skills are required for my job role?
            - Which training modules should I complete next?
            - Why was this course recommended?
            - Show my learning roadmap.""";
    private static final String OFFICER_EXAMPLES = """
            - Which department has the largest skill gap?
            - Which skills require the most attention?
            - What percentage of employees completed mandatory training?
            - Which training modules have low completion rates?
            - Which courses address the largest skill gaps?
            - Who needs training in a named skill?
            - Which employees have completed their training?""";

    @Override
    public String mode() {
        return "offline";
    }

    @Override
    public String model() {
        return null;
    }

    @Override
    public AiReply reply(String systemPrompt, List<ChatTurn> history, String message, ToolSession tools) {
        return new AiReply(answerTo(message, tools), mode(), null);
    }

    private String answerTo(String message, ToolSession tools) {
        String text = message.toLowerCase(Locale.ROOT);

        Matcher number = RECORD_NUMBER.matcher(text);
        if (number.find()) {
            return describeRecord(tools, Long.parseLong(number.group(1)));
        }
        if (NEXT_COURSE.matcher(text).find()) {
            return "Assigned training:\n" + trainingPlan(tools) + "\n\n" + recommendations(tools, message);
        }
        if (RECOMMENDATION.matcher(text).find()) {
            return recommendations(tools, message);
        }
        if (ROADMAP.matcher(text).find()) {
            return roadmap(tools, message);
        }
        if (WHO_NEEDS.matcher(text).find() && !ABOUT_ME.matcher(text).find()) {
            return whoNeeds(tools, text);
        }
        if (COURSE_PRIORITY.matcher(text).find() && !ABOUT_ME.matcher(text).find()) {
            return coursePriorities(tools);
        }
        if (isHowTo(text)) {
            return help(tools, topicFor(text));
        }
        if (SKILLS.matcher(text).find()) {
            return skills(tools, message, text);
        }
        if (COMPLIANCE.matcher(text).find()) {
            boolean personal = ABOUT_ME.matcher(text).find()
                    || !tools.user().isAdmin() && !ABOUT_EVERYONE.matcher(text).find();
            return personal ? trainingPlan(tools) : compliance(tools, text);
        }
        if (ANALYSIS.matcher(text).find()) {
            return cannotAnswer(tools);
        }
        DisplayStatus status = statusIn(text);
        if (text.contains("how many") || text.contains("count") || text.contains("summary")
                || text.contains("total")) {
            if (text.contains("module")) {
                return listModules(tools);
            }
            if (status == null && text.contains("employee") && !text.contains("record")) {
                return listEmployees(tools);
            }
            return summarise(tools, status);
        }
        if (status != null || text.contains("record") || text.contains("my training")) {
            return listRecords(tools, status);
        }
        if (text.contains("module") || text.contains("course")) {
            return listModules(tools);
        }
        if (text.contains("department")) {
            return listNames(tools, "departments", "Departments");
        }
        if (text.contains("instructor") || text.contains("trainer")) {
            return listNames(tools, "instructors", "Instructors");
        }
        if (text.contains("training type") || text.contains("types")) {
            return listNames(tools, "training_types", "Training types");
        }
        if (text.contains("employee")) {
            return listEmployees(tools);
        }
        if (text.contains("password") || text.contains("account") || text.contains("register")) {
            return help(tools, HelpTopic.ACCOUNTS);
        }
        if (text.contains("certificate")) {
            return help(tools, HelpTopic.COMPLETE_RECORD);
        }
        return cannotAnswer(tools);
    }

    private static String cannotAnswer(ToolSession tools) {
        return "I can't answer that in basic mode. I can answer questions such as:\n"
                + (tools.user().isAdmin() ? OFFICER_EXAMPLES : OWN_EXAMPLES) + "\n" + RECORD_EXAMPLES;
    }

    // ---------------------------------------------------------- skills

    private String skills(ToolSession tools, String message, String text) {
        Matcher named = NAMED_EMPLOYEE.matcher(message);
        if (named.find()) {
            return ownGaps(tools, named.group(1), false);
        }
        boolean requirements = text.contains("require") && !text.contains("gap")
                && !text.contains("attention");
        if (ABOUT_ME.matcher(text).find()) {
            return ownGaps(tools, null, requirements);
        }
        if (ABOUT_EVERYONE.matcher(text).find()) {
            return organisationGaps(tools, text);
        }
        if (!tools.user().isAdmin()) {
            return ownGaps(tools, null, requirements);
        }
        return requirements ? requirementList(tools) : organisationGaps(tools, text);
    }

    private String ownGaps(ToolSession tools, String employeeId, boolean requirementsOnly) {
        Map<String, Object> arguments = employeeId == null ? Map.of() : Map.of("employee_id", employeeId);
        return answer(tools.call("get_skill_gaps", arguments), data -> {
            var report = (GapReport) data;
            String who = report.whose().equals("your own") ? "you" : report.whose();
            if (report.skills().isEmpty()) {
                return "No skill requirements apply to " + who + " yet.";
            }
            if (requirementsOnly) {
                return "Skills required of " + who
                        + (report.jobRole() == null ? "" : " (" + report.jobRole() + ")") + ":\n"
                        + report.skills().stream()
                        .map(g -> "- %s: level %d, %s (current level %d)".formatted(
                                g.skill(), g.requiredLevel(), g.importance(), g.currentLevel()))
                        .collect(Collectors.joining("\n"));
            }
            String open = report.skills().stream()
                    .filter(g -> g.gap() > 0)
                    .limit(5)
                    .map(g -> "- %s (%s): %s".formatted(g.skill(), g.importance(), g.explanation()))
                    .collect(Collectors.joining("\n"));
            return "Skill gap score for %s: %s%% (0%% means every requirement is met). %s%s".formatted(
                    who, number(report.gapScore()), coverageNote(report.coverage()),
                    open.isEmpty() ? "\nThere are no gaps." : "\nLargest gaps:\n" + open);
        });
    }

    private String organisationGaps(ToolSession tools, String text) {
        return answer(tools.call("get_organisation_skill_gaps", Map.of()), data -> {
            var all = (OrganisationGaps) data;
            if (all.totals().employeesScored() == 0) {
                return "No skill requirements apply to any employee yet.";
            }
            String scope = "%d of %d employees have requirements. %s".formatted(
                    all.totals().employeesScored(), all.totals().employees(),
                    coverageNote(all.totals().coverage()));
            if (text.contains("department") && text.contains("coverage")) {
                return "Departments by share of required skills assessed, lowest first:\n"
                        + all.departments().stream()
                        .filter(d -> d.coverage() != null)
                        .sorted(Comparator.comparingDouble(OrganisationGapResponse.DepartmentGap::coverage))
                        .map(d -> "- %s: %s%% assessed (gap score %s%%)".formatted(
                                departmentName(d.department()), number(d.coverage()), number(d.averageScore())))
                        .collect(Collectors.joining("\n")) + "\n" + scope;
            }
            if (text.contains("department")) {
                return "Departments by average skill gap score, largest first:\n" + all.departments().stream()
                        .filter(d -> d.averageScore() != null)
                        .map(d -> "- %s: %s%% (%d employee(s) scored, coverage %s%%)".formatted(
                                departmentName(d.department()), number(d.averageScore()), d.employeesScored(),
                                number(d.coverage())))
                        .collect(Collectors.joining("\n")) + "\n" + scope;
            }
            if (text.contains("coverage") || text.contains("assess")) {
                return "Required skills by assessment coverage, lowest first:\n" + all.skills().stream()
                        .sorted(Comparator.comparingDouble(OrganisationGapResponse.SkillTotal::coverage))
                        .limit(10)
                        .map(s -> "- %s: %s%% (%d of %d not assessed)".formatted(s.skill(),
                                number(s.coverage()), s.employeesUnassessed(), s.employeesRequired()))
                        .collect(Collectors.joining("\n")) + "\n" + scope;
            }
            String rows = all.skills().stream()
                    .filter(s -> s.gapPoints() > 0)
                    .limit(5)
                    .map(s -> "- %s: %d gap points, %d of %d below the required level".formatted(
                            s.skill(), s.gapPoints(), s.employeesBelow(), s.employeesRequired()))
                    .collect(Collectors.joining("\n"));
            return rows.isEmpty()
                    ? "Every requirement is met. " + scope
                    : "Skills needing the most attention (gap points = missing levels x importance):\n"
                    + rows + "\n" + scope;
        });
    }

    private String requirementList(ToolSession tools) {
        return answer(tools.call("list_skill_requirements", Map.of()), data -> {
            List<?> rows = (List<?>) data;
            if (rows.isEmpty()) {
                return "No skill requirements have been set.";
            }
            return "Skill requirements (" + rows.size() + "):\n" + rows.stream()
                    .map(Requirement.class::cast)
                    .limit(25)
                    .map(r -> "- %s: %s level %d (%s)".formatted(
                            r.jobRole() == null ? r.department() : r.department() == null ? r.jobRole()
                                    : r.jobRole() + " in " + r.department(),
                            r.skill(), r.requiredLevel(), r.importance()))
                    .collect(Collectors.joining("\n"));
        });
    }

    // ---------------------------------------------------------- recommendations and plans

    private String recommendations(ToolSession tools, String message) {
        return answer(tools.call("get_recommendations", subjectOf(message)), data -> {
            var saved = (Suggestions) data;
            if (saved.courses().isEmpty()) {
                return "No course is recommended. " + saved.summary();
            }
            return "Saved recommendations for %s (generated %s%s):\n%s".formatted(
                    saved.whose().equals("your own") ? "you" : saved.whose(), saved.generatedOn(),
                    saved.outdated() ? ", and skills have changed since" : "",
                    saved.courses().stream().limit(5)
                            .map(c -> "%d. %s (%s): %s".formatted(c.rank(), c.module(),
                                    c.review() == ReviewStatus.PROPOSED ? "awaiting review"
                                            : c.review().name().toLowerCase(Locale.ROOT), c.reason()))
                            .collect(Collectors.joining("\n")));
        });
    }

    private String roadmap(ToolSession tools, String message) {
        return answer(tools.call("get_learning_roadmap", subjectOf(message)), data -> {
            var plan = (Roadmap) data;
            String steps = plan.steps().stream()
                    .map(s -> "%d. %s: %s".formatted(s.step(), s.module(), s.progress() == CourseState.NONE
                            ? "not started" : s.progress().name().toLowerCase(Locale.ROOT).replace('_', ' ')))
                    .collect(Collectors.joining("\n"));
            return "Learning roadmap for %s (%d of %d steps completed):\n%s\n%s".formatted(
                    plan.whose().equals("your own") ? "you" : plan.whose(), plan.completedSteps(),
                    plan.steps().size(), steps, plan.overview());
        });
    }

    private static Map<String, Object> subjectOf(String message) {
        Matcher named = NAMED_EMPLOYEE.matcher(message);
        return named.find() ? Map.of("employee_id", named.group(1)) : Map.of();
    }

    private String whoNeeds(ToolSession tools, String text) {
        ToolOutcome organisation = tools.call("get_organisation_skill_gaps", Map.of());
        if (organisation.isError()) {
            return organisation.error() + ".";
        }
        var skill = ((OrganisationGaps) organisation.data()).skills().stream()
                .filter(s -> text.contains(s.skill().toLowerCase(Locale.ROOT)))
                .findFirst();
        if (skill.isEmpty()) {
            return "Name a required skill, for example: Who needs training in "
                    + ((OrganisationGaps) organisation.data()).skills().stream()
                    .findFirst().map(OrganisationGapResponse.SkillTotal::skill).orElse("a skill") + "?";
        }
        return answer(tools.call("find_employees_needing_skill", Map.of("skill", skill.get().skill())), data -> {
            var need = (SkillNeed) data;
            if (need.employees().isEmpty()) {
                return "Nobody is below the required level in " + need.skill() + ".";
            }
            return "%d employee(s) are below the required level in %s:\n%s".formatted(need.totalNeeding(),
                    need.skill(), need.employees().stream()
                            .map(e -> "- %s (%s): level %d of %d%s".formatted(e.employeeId(),
                                    departmentName(e.department()), e.currentLevel(), e.requiredLevel(),
                                    e.assessment() == SkillEvidence.UNASSESSED
                                            || e.assessment() == SkillEvidence.SELF_ONLY ? ", not assessed" : ""))
                            .collect(Collectors.joining("\n")));
        });
    }

    private String coursePriorities(ToolSession tools) {
        return answer(tools.call("get_workforce_statistics", Map.of()), data -> {
            var statistics = (WorkforceStatistics) data;
            if (statistics.coursesByGapPointsClosed().isEmpty()) {
                return "No offered course would close a skill gap at the moment.";
            }
            return "Courses by weighted gap points they could close:\n" + statistics.coursesByGapPointsClosed()
                    .stream().limit(5)
                    .map(c -> "- %s: %d gap points for %d employee(s)".formatted(
                            c.module(), c.gapPoints(), c.employeesHelped()))
                    .collect(Collectors.joining("\n"));
        });
    }

    // ---------------------------------------------------------- assigned training

    private String trainingPlan(ToolSession tools) {
        return answer(tools.call("get_training_plan", Map.of()), data -> {
            var plan = (Plan) data;
            if (plan.courses().isEmpty()) {
                return "No training is assigned to you.";
            }
            List<PlanLine> open = plan.courses().stream()
                    .filter(c -> c.status() != AssignmentStatus.COMPLETED)
                    .sorted(Comparator.<PlanLine, Boolean>comparing(c -> c.status() != AssignmentStatus.OVERDUE)
                            .thenComparing(PlanLine::dueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(PlanLine::module))
                    .toList();
            if (open.isEmpty()) {
                return "You have completed all %d assigned course(s).".formatted(plan.courses().size());
            }
            return "Assigned training still to complete (%d of %d):\n%s".formatted(
                    open.size(), plan.courses().size(), open.stream()
                            .map(c -> "- %s: %s%s%s".formatted(c.module(),
                                    c.status().name().toLowerCase(Locale.ROOT).replace('_', ' '),
                                    c.dueDate() == null ? "" : ", due " + c.dueDate(),
                                    c.mandatory() ? ", mandatory" : ""))
                            .collect(Collectors.joining("\n")));
        });
    }

    private String compliance(ToolSession tools, String text) {
        return answer(tools.call("get_training_compliance", Map.of()), data -> {
            var figures = (Compliance) data;
            if (figures.modulesLowestFirst().isEmpty()) {
                return "No training has been assigned yet.";
            }
            if (text.contains("module") || text.contains("which course")) {
                return "Completion of assigned training by module, lowest first:\n"
                        + rates(figures.modulesLowestFirst().stream().limit(10).toList());
            }
            if (text.contains("department")) {
                return "Completion of assigned training by department:\n" + rates(figures.departments());
            }
            if (figures.employeesWithMandatory() == 0) {
                return "No employee has mandatory training at the moment.";
            }
            return ("%d of %d employees with mandatory training have completed all of it (%s%%). "
                    + "%d of %d mandatory assignments are complete (%s%%). Overdue assigned courses: %d.").formatted(
                    figures.employeesCompliant(), figures.employeesWithMandatory(),
                    number(figures.percentEmployeesCompliant()), figures.mandatoryCompleted(),
                    figures.mandatoryAssignments(), number(figures.percentMandatoryCompleted()), figures.overdue());
        });
    }

    private static String rates(List<Rate> rows) {
        return rows.stream()
                .map(r -> "- %s: %d of %d completed (%s%%)".formatted(
                        r.name(), r.completed(), r.assigned(), number(r.percentCompleted())))
                .collect(Collectors.joining("\n"));
    }

    private static String coverageNote(Double coverage) {
        if (coverage == null || coverage >= 100) {
            return "All required skills have been assessed.";
        }
        return "Only %s%% of required skills have been assessed; the rest count as level 0."
                .formatted(number(coverage));
    }

    private static String departmentName(String department) {
        return department == null ? "No department" : department;
    }

    /** 45.0 is written as "45". */
    private static String number(Double value) {
        return value == Math.rint(value) ? Long.toString(value.longValue()) : value.toString();
    }

    private static boolean isHowTo(String text) {
        return text.startsWith("how do") || text.startsWith("how to") || text.startsWith("how can")
                || text.startsWith("explain") || text.contains("how do i") || text.startsWith("what does")
                || text.contains("mean");
    }

    private static HelpTopic topicFor(String text) {
        if (text.contains("password") || text.contains("account") || text.contains("register")) {
            return HelpTopic.ACCOUNTS;
        }
        if (SKILLS.matcher(text).find() || text.contains("coverage")) {
            return HelpTopic.SKILLS;
        }
        // Before "review": "what does under review mean" is a question about statuses.
        if (text.contains("status") || text.contains("mean")) {
            return HelpTopic.STATUSES;
        }
        if (text.contains("review") || text.contains("approve") || text.contains("verify")) {
            return HelpTopic.REVIEW_RECORD;
        }
        if (text.contains("expired")) {
            return HelpTopic.STATUSES;
        }
        if (text.contains("upload") || text.contains("certificate") || text.contains("complete")) {
            return HelpTopic.COMPLETE_RECORD;
        }
        if (text.contains("module") || text.contains("instructor") || text.contains("department")) {
            return HelpTopic.CATALOG;
        }
        return HelpTopic.CREATE_RECORD;
    }

    private static DisplayStatus statusIn(String text) {
        if (text.contains("in progress") || text.contains("ongoing") || text.contains("pending training")) {
            return DisplayStatus.IN_PROGRESS;
        }
        if (text.contains("under review") || text.contains("waiting") || text.contains("awaiting")) {
            return DisplayStatus.UNDER_REVIEW;
        }
        if (text.contains("rejected") || text.contains("invalid")) {
            return DisplayStatus.REJECTED;
        }
        if (text.contains("expired")) {
            return DisplayStatus.EXPIRED;
        }
        return text.contains("complet") || text.contains("approved") ? DisplayStatus.COMPLETED : null;
    }

    private String help(ToolSession tools, HelpTopic topic) {
        return answer(tools.call("get_help", Map.of("topic", topic.name())), data -> {
            var article = (HelpTopic.Article) data;
            StringBuilder reply = new StringBuilder(article.title()).append(':');
            for (int i = 0; i < article.steps().size(); i++) {
                reply.append('\n').append(i + 1).append(". ").append(article.steps().get(i));
            }
            return reply.toString();
        });
    }

    private String summarise(ToolSession tools, DisplayStatus status) {
        return answer(tools.call("get_training_summary", Map.of()), data -> {
            var summary = (Summary) data;
            if (status != null) {
                return "%d record(s) are %s (%s).".formatted(
                        summary.byStatus().get(status), label(status), summary.scope());
            }
            String breakdown = summary.byStatus().entrySet().stream()
                    .map(e -> "- " + label(e.getKey()) + ": " + e.getValue())
                    .collect(Collectors.joining("\n"));
            return "There are %d training record(s) (%s).\n%s"
                    .formatted(summary.totalRecords(), summary.scope(), breakdown);
        });
    }

    private String listRecords(ToolSession tools, DisplayStatus status) {
        Map<String, Object> arguments = status == null ? Map.of() : Map.of("status", status.name());
        return answer(tools.call("search_training_records", arguments), data -> {
            var list = (RecordList) data;
            String kind = status == null ? "" : label(status) + " ";
            if (list.records().isEmpty()) {
                return "There are no %srecords (%s).".formatted(kind, list.scope());
            }
            String rows = list.records().stream()
                    .map(r -> "- #%d %s: %s (%s)".formatted(
                            r.recordId(), r.employeeName(), r.module(), label(r.status())))
                    .collect(Collectors.joining("\n"));
            return "Showing %d of %d %srecord(s) (%s):\n%s".formatted(
                    list.records().size(), list.totalMatches(), kind, list.scope(), rows);
        });
    }

    private String describeRecord(ToolSession tools, long id) {
        return answer(tools.call("get_training_record", Map.of("record_id", id)), data -> {
            var r = (RecordSummary) data;
            return "Record #%d (%s, %s) is currently %s.%s".formatted(r.recordId(), r.employeeName(),
                    r.module(), label(r.status()),
                    r.issueDate() == null ? "" : " Certificate issued on " + r.issueDate() + ".");
        });
    }

    private String listModules(ToolSession tools) {
        return answer(tools.call("list_training_modules", Map.of()), data -> {
            List<?> modules = (List<?>) data;
            if (modules.isEmpty()) {
                return "No training modules are available.";
            }
            return "Available training modules (" + modules.size() + "):\n" + modules.stream()
                    .map(ModuleSummary.class::cast)
                    .map(m -> "- " + m.name() + " (" + m.trainingType() + ")"
                            + (m.advisedFirst().isEmpty()
                            ? "" : ", advised after " + String.join(" and ", m.advisedFirst())))
                    .collect(Collectors.joining("\n"));
        });
    }

    private String listNames(ToolSession tools, String kind, String title) {
        return answer(tools.call("list_reference_data", Map.of("kind", kind)), data -> {
            List<?> names = (List<?>) data;
            return names.isEmpty()
                    ? "The list is empty."
                    : title + ":\n" + names.stream().map(n -> "- " + n).collect(Collectors.joining("\n"));
        });
    }

    private String listEmployees(ToolSession tools) {
        return answer(tools.call("search_employees", Map.of()), data -> {
            var list = (EmployeeList) data;
            return "Showing %d of %d employee(s):\n%s".formatted(list.employees().size(), list.totalMatches(),
                    list.employees().stream()
                            .map(e -> "- " + e.name() + " (" + e.employeeId() + ")")
                            .collect(Collectors.joining("\n")));
        });
    }

    private static String answer(ToolOutcome outcome, Function<Object, String> format) {
        return outcome.isError() ? outcome.error() + "." : format.apply(outcome.data());
    }

    private static String label(DisplayStatus status) {
        return switch (status) {
            case IN_PROGRESS -> "in progress";
            case UNDER_REVIEW -> "under review";
            case COMPLETED -> "completed";
            case REJECTED -> "rejected";
            case EXPIRED -> "expired";
        };
    }
}
