package com.MyNicProject.hrms.ai;

/** Wrapper so the selected provider can be injected without ambiguity. */
public record ActiveAiProvider(AiProvider provider) {
}
