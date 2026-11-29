package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Used for departments and training types. {@code active} is ignored for departments. */
public record NamedItemRequest(
        @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @Size(max = 500) String description,
        Boolean active) {
}
