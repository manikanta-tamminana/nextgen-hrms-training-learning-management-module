package com.MyNicProject.hrms.controller;

import com.MyNicProject.hrms.ai.*;
import com.MyNicProject.hrms.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {

    private final AssistantService assistant;

    @GetMapping("/status")
    public AssistantStatus status() {
        return assistant.status();
    }

    @PostMapping("/chat")
    public ChatResponse chat(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody ChatRequest request) {
        return assistant.chat(user, request);
    }
}
