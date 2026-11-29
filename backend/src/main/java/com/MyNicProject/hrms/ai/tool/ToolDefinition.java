package com.MyNicProject.hrms.ai.tool;

import com.MyNicProject.hrms.security.CurrentUser;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * A read-only operation the assistant may request.
 *
 * @param properties JSON Schema properties of the arguments
 * @param adminOnly  hidden from, and refused to, non-administrators
 */
public record ToolDefinition(
        String name,
        String description,
        Map<String, Object> properties,
        List<String> required,
        boolean adminOnly,
        BiFunction<CurrentUser, ToolArguments, Object> handler) {
}
