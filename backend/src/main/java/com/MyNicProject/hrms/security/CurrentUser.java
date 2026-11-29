package com.MyNicProject.hrms.security;

import com.MyNicProject.hrms.entity.Role;

/** The signed-in person, as loaded from the database for this request. */
public record CurrentUser(String employeeId, String name, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
