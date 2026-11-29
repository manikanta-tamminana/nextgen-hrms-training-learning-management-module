package com.MyNicProject.hrms.ai.tool;

/** Either data or a short, safe explanation of why there is none. */
public record ToolOutcome(Object data, String error) {

    public static ToolOutcome ok(Object data) {
        return new ToolOutcome(data, null);
    }

    public static ToolOutcome failed(String error) {
        return new ToolOutcome(null, error);
    }

    public boolean isError() {
        return error != null;
    }
}
