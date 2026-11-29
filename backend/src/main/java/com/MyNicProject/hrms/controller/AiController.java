package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.ai.AssistantService;
import com.MyNicProject.hrms.ai.AssistantStatus;
import com.MyNicProject.hrms.ai.remote.AiContracts;
import com.MyNicProject.hrms.ai.remote.AiServiceClient;
import com.MyNicProject.hrms.dto.AiStatusResponse;
import com.MyNicProject.hrms.dto.AiUsageResponse;
import com.MyNicProject.hrms.service.AiUsageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AssistantService assistant;
    private final AiServiceClient service;
    private final AiUsageService usage;

    /** What is really answering, so screens can label results honestly. */
    @GetMapping("/status")
    public AiStatusResponse status() {
        AssistantStatus chat = assistant.status();
        var health = service.health().filter(AiContracts.Health::ready);
        String reason = !service.configured() ? "No AI service is configured"
                : health.isEmpty() ? "The AI service is not ready"
                : usage.budgetSpent() ? "The daily AI usage budget is used up" : null;
        return new AiStatusResponse(chat, new AiStatusResponse.Generation(reason == null,
                health.map(AiContracts.Health::provider).orElse(null),
                health.map(AiContracts.Health::model).orElse(null), reason));
    }

    @GetMapping("/usage")
    @PreAuthorize("hasRole('ADMIN')")
    public AiUsageResponse usage(@RequestParam(defaultValue = "30") int days) {
        return usage.summary(days);
    }
}
