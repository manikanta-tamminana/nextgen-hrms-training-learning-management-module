package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.AiNarrative;
import com.MyNicProject.hrms.entity.AiStatus;
import com.MyNicProject.hrms.entity.TextSource;

/**
 * The model-written part of a result.
 *
 * @param source who wrote {@code text}: AI, MOCK (test stand-in) or RULES when there is no model text
 * @param text   the model's overview, or null
 * @param note   why there is no model text, or null
 */
public record NarrativeResponse(AiStatus status, TextSource source, String model, String promptVersion,
                                String note, String text) {

    public static NarrativeResponse of(AiNarrative narrative, String text) {
        return new NarrativeResponse(narrative.getStatus(), narrative.getSource(), narrative.getModel(),
                narrative.getPromptVersion(), narrative.getNote(), text);
    }
}
