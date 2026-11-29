package com.MyNicProject.hrms.entity;

public enum AccountStatus {
    /** Employee exists in the directory but has no login. */
    NO_ACCOUNT,
    /** Self-registered and waiting for a reporting officer. */
    PENDING,
    ACTIVE,
    REJECTED,
    DISABLED
}
