package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.ai.AssistantStatus;

public record AiStatusResponse(AssistantStatus assistant, Generation generation) {

    /**
     * Written explanations, roadmap guidance and insight interpretation.
     *
     * @param available false means these show rule-written text only
     * @param provider  "claude" or "mock"; null when unavailable
     * @param reason    why they are unavailable, or null
     */
    public record Generation(boolean available, String provider, String model, String reason) {
    }
}
