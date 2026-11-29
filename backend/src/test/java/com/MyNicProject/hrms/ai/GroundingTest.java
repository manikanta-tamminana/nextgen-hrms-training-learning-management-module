package com.MyNicProject.hrms.ai;

import com.MyNicProject.hrms.ai.remote.Grounding;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroundingTest {

    private final Grounding grounding = Grounding.in("{\"score\":45.50,\"level\":3,\"title\":\"ISO 27001\"}");

    @Test
    void acceptsOnlySuppliedNumbersComparedByValue() {
        assertTrue(grounding.accepts("A score of 45.5% and level 3.0 in ISO 27001.", 200));
        assertTrue(grounding.accepts("No figures at all.", 200));
        assertFalse(grounding.accepts("A score of 45%.", 200));
        assertFalse(grounding.accepts("It takes 2 weeks.", 200));
    }

    @Test
    void refusesLinksBlankAndOversizedText() {
        assertFalse(grounding.accepts("See https://example.com", 200));
        assertFalse(grounding.accepts("See WWW.example.com", 200));
        assertFalse(grounding.accepts("  ", 200));
        assertFalse(grounding.accepts(null, 200));
        assertFalse(grounding.accepts("long", 3));
    }
}
