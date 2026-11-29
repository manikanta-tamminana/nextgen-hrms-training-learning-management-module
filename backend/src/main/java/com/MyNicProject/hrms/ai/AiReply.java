package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.remote.AiContracts.Meta;

/**
 * One finished answer.
 *
 * @param mode  "ai", "mock" or "offline"
 * @param usage tokens and model, or null when no model was involved
 */
public record AiReply(String text, String mode, Meta usage) {
}
