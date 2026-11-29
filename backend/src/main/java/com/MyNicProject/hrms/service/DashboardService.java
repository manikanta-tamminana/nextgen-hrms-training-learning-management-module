package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.DashboardResponse;
import com.MyNicProject.hrms.dto.TrainingRecordFilter;
import com.MyNicProject.hrms.entity.*;
import com.MyNicProject.hrms.repository.*;
import com.MyNicProject.hrms.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private static final int MONTHS = 6;
    public static final int EXPIRY_WARNING_DAYS = 60;

    private final TrainingRecordRepository records;
    private final EmployeeRepository employees;
    private final TrainingModuleRepository modules;
    private final TrainingRecordService recordService;
    private final Clock clock;

    public DashboardResponse summary(CurrentUser user) {
        String scope = user.isAdmin() ? null : user.employeeId();
        LocalDate today = LocalDate.now(clock);
        Map<DisplayStatus, Long> byStatus = statusCounts(user);

        return new DashboardResponse(
                user.isAdmin(),
                byStatus.values().stream().mapToLong(Long::longValue).sum(),
                byStatus,
                records.countExpiringBetween(scope, today, today.plusDays(EXPIRY_WARNING_DAYS)),
                user.isAdmin() ? employees.countByAccountStatus(AccountStatus.ACTIVE) : null,
                user.isAdmin() ? employees.countByAccountStatus(AccountStatus.PENDING) : null,
                modules.findAllByOrderByNameAsc().stream().filter(TrainingModule::isActive).count(),
                records.countByDepartment(scope),
                records.countByType(scope),
                records.countByModule(scope, PageRequest.of(0, 5)),
                monthlySubmissions(scope, today),
                recordService.search(user, TrainingRecordFilter.builder().build(),
                        TrainingRecordService.pageRequest(0, 5, "createdAt", "desc")).items());
    }

    /** Every status is present, with zero where there are no records. */
    public Map<DisplayStatus, Long> statusCounts(CurrentUser user) {
        Map<DisplayStatus, Long> counts = new EnumMap<>(DisplayStatus.class);
        for (DisplayStatus status : DisplayStatus.values()) {
            counts.put(status, 0L);
        }
        LocalDate today = LocalDate.now(clock);
        for (StatusCount row : records.countByStatus(user.isAdmin() ? null : user.employeeId(), today)) {
            // The same rule that labels a single record, applied to the two halves of the group:
            // "yesterday" stands in for a past expiry date, null for a valid one.
            add(counts, DisplayStatus.of(row.status(), row.approvalStatus(), today.minusDays(1), today),
                    row.pastExpiry());
            add(counts, DisplayStatus.of(row.status(), row.approvalStatus(), null, today),
                    row.total() - row.pastExpiry());
        }
        return counts;
    }

    private static void add(Map<DisplayStatus, Long> counts, DisplayStatus status, long amount) {
        counts.merge(status, amount, Long::sum);
    }

    private List<NamedCount> monthlySubmissions(String scope, LocalDate today) {
        YearMonth current = YearMonth.from(today);
        Map<YearMonth, Long> months = new LinkedHashMap<>();
        for (int back = MONTHS - 1; back >= 0; back--) {
            months.put(current.minusMonths(back), 0L);
        }
        records.findCreationTimes(scope, current.minusMonths(MONTHS - 1).atDay(1).atStartOfDay())
                .forEach(time -> months.computeIfPresent(YearMonth.from(time), (month, count) -> count + 1));
        return months.entrySet().stream()
                .map(entry -> new NamedCount(entry.getKey().toString(), entry.getValue()))
                .toList();
    }
}
