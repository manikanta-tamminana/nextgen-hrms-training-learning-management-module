package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.DisplayStatus;
import lombok.Builder;

/** Search criteria. Blank strings are treated as "not filtered". */
@Builder(toBuilder = true)
public record TrainingRecordFilter(
        String query,
        String employeeQuery,
        String moduleQuery,
        String employeeId,
        Long departmentId,
        Long moduleId,
        Long typeId,
        Long instructorId,
        DisplayStatus status,
        Boolean hasCertificate) {

    public TrainingRecordFilter {
        query = blankToNull(query);
        employeeQuery = blankToNull(employeeQuery);
        moduleQuery = blankToNull(moduleQuery);
        employeeId = blankToNull(employeeId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
