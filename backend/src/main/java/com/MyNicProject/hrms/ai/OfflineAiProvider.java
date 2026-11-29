package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.tool.HelpTopic;
import com.MyNicProject.hrms.ai.tool.HrmsToolbox.*;
import com.MyNicProject.hrms.ai.tool.ToolOutcome;
import com.MyNicProject.hrms.ai.tool.ToolSession;
import com.MyNicProject.hrms.entity.DisplayStatus;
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
    private static final String EXAMPLES = """
            I can answer questions such as:
            - How many training records are there?
            - Which employees have completed their training?
            - Show me the available training modules.
            - How do I create a training record?
            - What is the status of record 12?""";

    @Override
    public String mode() {
        return "offline";
    }

    @Override
    public String model() {
        return null;
    }

    @Override
    public String reply(String systemPrompt, List<ChatTurn> history, String message, ToolSession tools) {
        String text = message.toLowerCase(Locale.ROOT);

        Matcher number = RECORD_NUMBER.matcher(text);
        if (number.find()) {
            return describeRecord(tools, Long.parseLong(number.group(1)));
        }
        if (isHowTo(text)) {
            return help(tools, topicFor(text));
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
        return EXAMPLES;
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
                    .map(m -> "- " + m.name() + " (" + m.trainingType() + ")")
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
