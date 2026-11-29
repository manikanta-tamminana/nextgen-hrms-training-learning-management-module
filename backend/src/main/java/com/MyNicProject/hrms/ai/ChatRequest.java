package com.MyNicProject.hrms.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ChatRequest(
        @NotBlank(message = "Type a message") @Size(max = 2000, message = "Keep messages under 2000 characters")
        String message,
        @Size(max = 20, message = "Conversation history is too long") List<@Valid ChatTurn> history) {

    public ChatRequest {
        history = history == null ? List.of() : history;
    }
}
