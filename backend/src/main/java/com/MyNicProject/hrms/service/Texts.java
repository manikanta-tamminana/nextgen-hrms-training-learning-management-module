package com.MyNicProject.hrms.service;

import java.util.List;

/** Small text helpers for stored results. */
final class Texts {

    private Texts() {
    }

    static String cut(String text, int maximum) {
        return text == null || text.length() <= maximum ? text : text.substring(0, maximum - 1) + "…";
    }

    static String trimToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    /** One entry per line, or null for an empty list. */
    static String lines(List<String> entries, int maximum) {
        return entries.isEmpty() ? null : cut(String.join("\n", entries), maximum);
    }

    static List<String> split(String lines) {
        return lines == null ? List.of() : List.of(lines.split("\n"));
    }
}
