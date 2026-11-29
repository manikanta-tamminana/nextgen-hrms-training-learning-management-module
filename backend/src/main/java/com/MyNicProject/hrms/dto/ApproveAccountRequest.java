package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.Role;
import jakarta.validation.constraints.NotNull;

public record ApproveAccountRequest(@NotNull(message = "Role is required") Role role) {
}
