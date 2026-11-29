package com.MyNicProject.hrms.entity;

/** What a person's current level in a required skill rests on. Calculated, never stored. */
public enum SkillEvidence {
    /** A reporting officer confirmed the level that counts. */
    VERIFIED,
    /** Approved, unexpired training gives the level that counts. */
    TRAINING,
    /** Only the person's own rating exists, which does not count. */
    SELF_ONLY,
    /** Nothing is known. It counts as level 0. */
    UNASSESSED
}
