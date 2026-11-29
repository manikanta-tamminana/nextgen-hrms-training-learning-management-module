package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** The complete list of courses advised before a module; it replaces the previous list. */
public record PrerequisitesRequest(
        @NotNull(message = "Courses are required") @Size(max = 10, message = "At most 10 prerequisites per module")
        List<@NotNull(message = "Course is required") Long> moduleIds) {
}
