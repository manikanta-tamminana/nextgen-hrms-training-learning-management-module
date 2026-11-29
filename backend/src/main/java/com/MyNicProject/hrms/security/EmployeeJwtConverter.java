package com.MyNicProject.hrms.security;

import com.MyNicProject.hrms.entity.AccountStatus;
import com.MyNicProject.hrms.entity.Employee;
import com.MyNicProject.hrms.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/**
 * A valid signature is not enough: the account is re-read on every request, so
 * disabling a person, changing their role or resetting their password takes
 * effect immediately instead of when the token expires.
 */
@Component
@RequiredArgsConstructor
public class EmployeeJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final EmployeeRepository employees;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Number version = jwt.getClaim(TokenService.VERSION_CLAIM);
        Employee employee = employees.findById(jwt.getSubject())
                .filter(candidate -> candidate.getAccountStatus() == AccountStatus.ACTIVE)
                .filter(candidate -> version != null && version.intValue() == candidate.getTokenVersion())
                .orElseThrow(() -> new InvalidBearerTokenException("The session is no longer valid"));
        return new CurrentUserAuthentication(
                new CurrentUser(employee.getEmployeeId(), employee.getName(), employee.getRole()), jwt);
    }
}
