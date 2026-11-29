package com.MyNicProject.hrms.config;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.entity.Role;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import com.MyNicProject.hrms.service.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first administrator from environment variables. It does nothing
 * once any active administrator exists, so it can never reset a live account.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AppProperties properties;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (employees.countByRoleAndAccountStatus(Role.ADMIN, AccountStatus.ACTIVE) > 0) {
            return;
        }
        var bootstrap = properties.bootstrap();
        String id = bootstrap.adminId().trim();
        if (id.isEmpty() || bootstrap.adminPassword().isEmpty()) {
            log.warn("No active administrator. Set ADMIN_BOOTSTRAP_ID and ADMIN_BOOTSTRAP_PASSWORD "
                    + "and restart to create one.");
            return;
        }
        passwordPolicy.check(id, bootstrap.adminPassword());
        Employee admin = employees.findById(id).orElseGet(() -> {
            Employee created = new Employee();
            created.setEmployeeId(id);
            created.setName(bootstrap.adminName());
            return created;
        });
        admin.setPasswordHash(passwordEncoder.encode(bootstrap.adminPassword()));
        admin.setRole(Role.ADMIN);
        admin.setAccountStatus(AccountStatus.ACTIVE);
        admin.revokeTokens();
        employees.save(admin);
        log.info("Created the first administrator account '{}'", id);
    }
}
