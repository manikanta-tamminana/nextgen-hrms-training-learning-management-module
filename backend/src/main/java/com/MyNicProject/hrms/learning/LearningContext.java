package com.MyNicProject.hrms.learning;

import com.MyNicProject.hrms.service.SkillGapCalculator;

import java.util.Map;
import java.util.Set;

/**
 * Everything about one person that recommendations and roadmaps are based on.
 *
 * @param levels   current level of every skill the person has any evidence or requirement for
 * @param states   only courses where something is recorded; others are {@link CourseState#NONE}
 * @param assigned courses that are mandatory for the person or that they are enrolled in
 * @param catalog  every course, including those no longer offered, by ID
 */
public record LearningContext(SkillGapCalculator.Assessment assessment, Map<Long, Integer> levels,
                              Map<Long, CourseState> states, Set<Long> assigned, Map<Long, Course> catalog) {

    public CourseState stateOf(Long courseId) {
        return states.getOrDefault(courseId, CourseState.NONE);
    }
}
