package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.Instructor;

public record InstructorResponse(Long id, String name, String organization, String email, boolean active) {

    public static InstructorResponse from(Instructor instructor) {
        return new InstructorResponse(instructor.getId(), instructor.getName(),
                instructor.getOrganization(), instructor.getEmail(), instructor.isActive());
    }

    public InstructorResponse withoutContact() {
        return new InstructorResponse(id, name, organization, null, active);
    }
}
