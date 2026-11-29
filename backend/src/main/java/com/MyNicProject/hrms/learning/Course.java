package com.MyNicProject.hrms.learning;

import java.util.List;
import java.util.Map;

/**
 * A course as the planning rules see it.
 *
 * @param teaches  skill ID to the level the course teaches
 * @param requires courses advised first
 */
public record Course(Long id, String name, String description, boolean active, Map<Long, Integer> teaches,
                     List<Long> requires) {
}
