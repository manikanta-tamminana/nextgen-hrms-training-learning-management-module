package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.DisplayStatus;
import com.MyNicProject.hrms.repository.NamedCount;

import java.util.List;
import java.util.Map;

/**
 * For administrators the numbers cover the organisation; for employees only
 * their own records, and the administrator-only values are null.
 */
public record DashboardResponse(
        boolean organisationWide,
        long totalRecords,
        Map<DisplayStatus, Long> byStatus,
        long expiringSoon,
        Long activeEmployees,
        Long pendingRegistrations,
        long activeModules,
        List<NamedCount> byDepartment,
        List<NamedCount> byType,
        List<NamedCount> topModules,
        List<NamedCount> monthlySubmissions,
        List<TrainingRecordResponse> recentRecords) {
}
