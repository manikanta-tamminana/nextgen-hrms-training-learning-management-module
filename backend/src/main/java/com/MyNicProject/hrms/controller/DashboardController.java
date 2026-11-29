package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.dto.DashboardResponse;
import com.MyNicProject.hrms.security.CurrentUser;
import com.MyNicProject.hrms.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboard;

    @GetMapping
    public DashboardResponse summary(@AuthenticationPrincipal CurrentUser user) {
        return dashboard.summary(user);
    }
}
