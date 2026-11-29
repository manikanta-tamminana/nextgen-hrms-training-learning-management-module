package com.MyNicProject.hrms.dto;

/** The scale used everywhere: 1 Awareness, 2 Basic, 3 Working, 4 Advanced, 5 Expert. */
public final class SkillLevels {

    public static final int MIN = 1;
    public static final int MAX = 5;
    public static final String MESSAGE = "Level must be from 1 to 5";

    private SkillLevels() {
    }
}
