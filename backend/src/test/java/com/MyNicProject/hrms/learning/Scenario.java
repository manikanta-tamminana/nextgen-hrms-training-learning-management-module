package com.MyNicProject.hrms.learning;

import com.MyNicProject.hrms.dto.SkillGapResponse.Gap;
import com.MyNicProject.hrms.dto.SkillProfileResponse.Line;
import com.MyNicProject.hrms.service.SkillGapAccess;

import java.util.*;

/** Builds a made-up employee and course catalog without Spring or a database. */
final class Scenario {

    private final List<Line> lines = new ArrayList<>();
    private final Map<Long, Integer> levels = new HashMap<>();
    private final Map<Long, CourseState> states = new HashMap<>();
    private final Set<Long> assigned = new HashSet<>();
    private final Map<String, Long> skillIds = new HashMap<>();
    private final Map<String, Draft> courses = new LinkedHashMap<>();

    private static final class Draft {
        private long id;
        private boolean active = true;
        private final Map<Long, Integer> teaches = new HashMap<>();
        private final List<String> requires = new ArrayList<>();
    }

    /** A required skill with a verified current level. */
    Scenario need(String skill, int required, int current, int importance) {
        long id = skill(skill);
        lines.add(new Line(id, skill, null, required, importance, null, current == 0 ? null : current, null,
                null, null, current));
        levels.put(id, current);
        return this;
    }

    Scenario course(String name, Object... skillAndLevel) {
        Draft draft = draft(name);
        for (int i = 0; i < skillAndLevel.length; i += 2) {
            draft.teaches.put(skill((String) skillAndLevel[i]), (Integer) skillAndLevel[i + 1]);
        }
        return this;
    }

    Scenario requires(String name, String... first) {
        draft(name).requires.addAll(List.of(first));
        return this;
    }

    Scenario inactive(String name) {
        draft(name).active = false;
        return this;
    }

    Scenario state(String name, CourseState state) {
        states.put(draft(name).id, state);
        return this;
    }

    Scenario assigned(String name) {
        assigned.add(draft(name).id);
        return this;
    }

    /** @param seed changes the order courses are listed in, which must not change any result */
    LearningContext context(long seed) {
        List<String> names = new ArrayList<>(courses.keySet());
        Collections.shuffle(names, new Random(seed));
        Map<Long, Course> catalog = new LinkedHashMap<>();
        for (String name : names) {
            Draft d = courses.get(name);
            catalog.put(d.id, new Course(d.id, name, "", d.active, Map.copyOf(d.teaches),
                    d.requires.stream().map(r -> courses.get(r).id).toList()));
        }
        return new LearningContext(SkillGapAccess.assess(lines), Map.copyOf(levels), Map.copyOf(states),
                Set.copyOf(assigned), catalog);
    }

    LearningContext context() {
        return context(1);
    }

    private long skill(String name) {
        return skillIds.computeIfAbsent(name, n -> (long) skillIds.size() + 1);
    }

    private Draft draft(String name) {
        return courses.computeIfAbsent(name, n -> {
            Draft draft = new Draft();
            draft.id = courses.size() + 100;
            return draft;
        });
    }

    static List<String> names(List<RecommendationRanker.Ranked> ranked) {
        return ranked.stream().map(r -> r.course().name()).toList();
    }

    static int openPoints(LearningContext context) {
        return context.assessment().skills().stream().mapToInt(Gap::gapPoints).sum();
    }
}
