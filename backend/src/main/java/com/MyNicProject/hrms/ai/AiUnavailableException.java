package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.remote.AiContracts.Meta;

public class AiUnavailableException extends RuntimeException {

    /** Tokens already used by the failed request, if the service reported them. */
    private final transient Meta usage;

    public AiUnavailableException(String message, Throwable cause) {
        this(message, cause, null);
    }

    public AiUnavailableException(String message, Throwable cause, Meta usage) {
        super(message, cause);
        this.usage = usage;
    }

    public Meta usage() {
        return usage;
    }
}
