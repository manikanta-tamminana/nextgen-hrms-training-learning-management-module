package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.SkillProfileResponse;

import java.util.List;

/** Lets tests in other packages use the gap calculation. */
public final class SkillGapAccess {

    private SkillGapAccess() {
    }

    public static SkillGapCalculator.Assessment assess(List<SkillProfileResponse.Line> lines) {
        return SkillGapCalculator.assess(lines);
    }
}
