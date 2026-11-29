package com.MyNicProject.hrms.repository;

import java.util.Locale;

public final class SearchPatterns {

    public static final char ESCAPE = '\\';

    private SearchPatterns() {
    }

    /** Builds a LIKE pattern in which the user's % and _ are ordinary characters. */
    public static String contains(String term) {
        String escaped = term.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
