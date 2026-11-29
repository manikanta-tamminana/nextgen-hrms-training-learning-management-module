package com.MyNicProject.hrms.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InstructorRequest(
        @NotBlank(message = "Name is required") @Size(max = 150) String name,
        @Size(max = 200) String organization,
        @Email(message = "Enter a valid email address") @Size(max = 254) String email,
        Boolean active) {
}
