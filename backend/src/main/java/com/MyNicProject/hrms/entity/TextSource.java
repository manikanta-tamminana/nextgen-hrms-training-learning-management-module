package com.MyNicProject.hrms.entity;

/** Who wrote a piece of text, so the screen can say so. */
public enum TextSource {
    /** Fixed rules in this application. */
    RULES,
    /** A language model. */
    AI,
    /** The test stand-in of the AI service. Not artificial intelligence. */
    MOCK
}
