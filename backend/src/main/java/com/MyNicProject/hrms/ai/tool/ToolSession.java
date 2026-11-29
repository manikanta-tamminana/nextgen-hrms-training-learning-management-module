package com.MyNicProject.hrms.ai.tool;

import com.MyNicProject.hrms.exception.ApiException;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * The tools of one chat request, permanently bound to the signed-in user. The
 * model chooses a tool name and arguments; it can never choose whose
 * permissions apply.
 */
@Slf4j
public class ToolSession {

    private final CurrentUser user;
    private final Map<String, ToolDefinition> tools = new LinkedHashMap<>();
    private final Set<String> used = new LinkedHashSet<>();

    ToolSession(CurrentUser user, List<ToolDefinition> all) {
        this.user = user;
        all.stream()
                .filter(tool -> user.isAdmin() || !tool.adminOnly())
                .forEach(tool -> tools.put(tool.name(), tool));
    }

    public CurrentUser user() {
        return user;
    }

    public Collection<ToolDefinition> definitions() {
        return tools.values();
    }

    public ToolOutcome call(String name, Map<String, Object> arguments) {
        ToolDefinition tool = tools.get(name);
        if (tool == null) {
            return ToolOutcome.failed("That information is not available to you");
        }
        used.add(name);
        try {
            return ToolOutcome.ok(tool.handler().apply(user, new ToolArguments(arguments)));
        } catch (IllegalArgumentException | ApiException e) {
            return ToolOutcome.failed(e.getMessage());
        } catch (RuntimeException e) {
            log.error("Assistant tool '{}' failed", name, e);
            return ToolOutcome.failed("The information could not be loaded");
        }
    }

    public List<String> toolsUsed() {
        return List.copyOf(used);
    }
}
