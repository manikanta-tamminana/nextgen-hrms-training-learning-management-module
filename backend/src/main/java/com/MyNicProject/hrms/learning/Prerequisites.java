package com.MyNicProject.hrms.learning;

import java.util.*;

/** Which advised courses a person still lacks. Plain Java. */
public final class Prerequisites {

    private Prerequisites() {
    }

    /**
     * A prerequisite is met by a valid certificate for it, or by already holding every
     * level it teaches: someone verified at that level does not need the introduction.
     */
    public static boolean met(Course course, CourseState state, Map<Long, Integer> levels) {
        if (state == CourseState.COMPLETED) {
            return true;
        }
        return !course.teaches().isEmpty() && course.teaches().entrySet().stream()
                .allMatch(e -> levels.getOrDefault(e.getKey(), 0) >= e.getValue());
    }

    /**
     * Every unmet prerequisite of a course, direct and indirect, in an order that can
     * be followed: a course appears after the ones it requires. A met prerequisite
     * ends its branch, since whatever led to it is no longer needed.
     */
    public static List<Course> unmet(Long courseId, Map<Long, Course> catalog,
                                     java.util.function.Predicate<Course> isMet) {
        List<Course> ordered = new ArrayList<>();
        walk(courseId, catalog, isMet, new HashSet<>(Set.of(courseId)), ordered);
        return ordered;
    }

    private static void walk(Long courseId, Map<Long, Course> catalog, java.util.function.Predicate<Course> isMet,
                             Set<Long> seen, List<Course> ordered) {
        Course course = catalog.get(courseId);
        if (course == null) {
            return;
        }
        course.requires().stream()
                .map(catalog::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(Course::name).thenComparing(Course::id))
                .forEach(required -> {
                    if (seen.add(required.id()) && !isMet.test(required)) {
                        walk(required.id(), catalog, isMet, seen, ordered);
                        ordered.add(required);
                    }
                });
    }
}
