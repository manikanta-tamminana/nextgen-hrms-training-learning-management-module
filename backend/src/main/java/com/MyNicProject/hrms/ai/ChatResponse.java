package com.MyNicProject.hrms.ai;

import java.util.List;

/**
 * @param mode   "ai" when a language model answered, "offline" for the built-in rules
 * @param notice set when the model could not be reached and the built-in answer was used
 */
public record ChatResponse(String reply, String mode, String notice, List<String> toolsUsed) {
}
