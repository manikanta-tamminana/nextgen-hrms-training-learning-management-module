package com.MyNicProject.hrms.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One earlier message. It comes from the browser, so it is untrusted text and nothing more. */
public record ChatTurn(
        @NotNull Speaker role,
        @NotBlank @Size(max = 4000) String content) {

    public enum Speaker {
        user,
        assistant
    }
}
