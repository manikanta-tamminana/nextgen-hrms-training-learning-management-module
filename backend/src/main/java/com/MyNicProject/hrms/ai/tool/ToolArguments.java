package com.MyNicProject.hrms.ai.tool;

import java.util.Locale;
import java.util.Map;

/** Model-supplied arguments, validated before use. */
public record ToolArguments(Map<String, Object> values) {

    private static final int MAX_TEXT = 100;

    public String text(String name) {
        Object value = values.get(name);
        if (value == null || value.toString().isBlank()) {
            return null;
        }
        String text = value.toString().trim();
        if (text.length() > MAX_TEXT) {
            throw new IllegalArgumentException("'" + name + "' is too long");
        }
        return text;
    }

    public Long number(String name) {
        Object value = values.get(name);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + name + "' must be a whole number");
        }
    }

    public <E extends Enum<E>> E option(String name, Class<E> type) {
        String value = text(name);
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("'" + value + "' is not a valid value for '" + name + "'");
        }
    }
}
