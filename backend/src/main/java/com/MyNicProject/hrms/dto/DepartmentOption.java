package com.MyNicProject.hrms.dto;

/** The only data exposed without signing in: needed by the registration form. */
public record DepartmentOption(Long id, String name) {
}
