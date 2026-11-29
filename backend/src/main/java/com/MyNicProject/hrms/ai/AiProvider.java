package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.tool.ToolSession;

import java.util.List;

/**
 * The only thing the rest of the application knows about a model vendor. To use
 * another provider, implement this interface and select it in
 * {@link AiProviderConfig}.
 */
public interface AiProvider {

    String mode();

    /** Model identifier, or null when no model is involved. */
    String model();

    /**
     * @param tools the only way to reach HRMS data; already limited to what the
     *              signed-in user may see
     * @throws AiUnavailableException if the provider cannot answer
     */
    AiReply reply(String systemPrompt, List<ChatTurn> history, String message, ToolSession tools);
}
