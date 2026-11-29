package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.ValidationRules;
import com.MyNicProject.hrms.exception.ApiException;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class PasswordPolicy {

    public void check(String employeeId, String password) {
        if (password.length() < ValidationRules.PASSWORD_MIN
                || password.getBytes(StandardCharsets.UTF_8).length > ValidationRules.PASSWORD_MAX) {
            throw ApiException.badRequest(ValidationRules.PASSWORD_MESSAGE);
        }
        if (password.isBlank() || password.equalsIgnoreCase(employeeId)) {
            throw ApiException.badRequest("Choose a password that is not blank or equal to the employee ID");
        }
    }
}
