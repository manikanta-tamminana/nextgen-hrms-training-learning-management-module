package com.MyNicProject.hrms.dto;

public final class ValidationRules {

    public static final String EMPLOYEE_ID_PATTERN = "^\\s*[A-Za-z0-9][A-Za-z0-9._-]{1,49}\\s*$";
    public static final String EMPLOYEE_ID_MESSAGE =
            "Use 2-50 letters, digits, dots, hyphens or underscores";
    public static final int PASSWORD_MIN = 8;
    /** BCrypt ignores everything after 72 bytes. */
    public static final int PASSWORD_MAX = 72;
    public static final String PASSWORD_MESSAGE = "Password must be 8 to 72 characters";

    private ValidationRules() {
    }
}
