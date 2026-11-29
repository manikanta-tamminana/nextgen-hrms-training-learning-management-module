package com.MyNicProject.hrms.learning;

import com.MyNicProject.hrms.dto.SkillGapResponse.Gap;

import java.util.*;

/**
 * Orders courses into a learning plan. Plain Java and fully repeatable.
 *
 * <ol>
 *   <li>Courses already started (or awaiting review) that help come first.</li>
 *   <li>Then, repeatedly, the course that closes the most remaining gap points per
 *       course needed, counting the advised courses that must come before it.</li>
 *   <li>It stops when no offered course closes anything more.</li>
 * </ol>
 *
 * Every course appears after the courses advised before it.
 */
public final class RoadmapPlanner {

    public static final String FORMULA_VERSION = "roadmap-v1";
    public static final int MAXIMUM_STEPS = 12;

    private RoadmapPlanner() {
    }

    /** @param prerequisiteOnly true when the step closes no gap and is there because a later one needs it */
    public record PlannedStep(Course course, List<RecommendationRanker.Closing> closes, List<String> requiresFirst,
                              boolean prerequisiteOnly, Double scoreAfter, String milestone, String outcome) {
    }

    public record Target(Long skillId, String skill, int currentLevel, int requiredLevel, int projectedLevel,
                         int importance) {
    }

    public record Plan(List<PlannedStep> steps, List<Target> targets, Double startScore, Double projectedScore,
                       String overview) {
    }

    public static Plan plan(LearningContext context) {
        List<Gap> required = context.assessment().skills();
        Map<Long, Integer> levels = new HashMap<>(context.levels());
        Map<Long, Course> catalog = context.catalog();
        Set<Long> planned = new LinkedHashSet<>();
        List<PlannedStep> steps = new ArrayList<>();

        // Work already under way, the most useful first.
        List<Course> started = catalog.values().stream()
                .filter(Course::active)
                .filter(c -> {
                    CourseState state = context.stateOf(c.id());
                    return state == CourseState.UNDER_REVIEW || state == CourseState.IN_PROGRESS
                            || state == CourseState.CORRECTION_NEEDED;
                })
                .sorted(Comparator.<Course>comparingInt(c -> context.stateOf(c.id()).ordinal())
                        .thenComparing(Comparator.<Course>comparingInt(c -> gain(c, required, levels)).reversed())
                        .thenComparing(Course::name).thenComparing(Course::id))
                .toList();
        for (Course course : started) {
            if (steps.size() < MAXIMUM_STEPS && gain(course, required, levels) > 0) {
                add(course, List.of(), required, levels, planned, steps);
            }
        }

        while (steps.size() < MAXIMUM_STEPS) {
            Choice best = null;
            for (Course course : catalog.values()) {
                if (!course.active() || planned.contains(course.id())
                        || context.stateOf(course.id()) == CourseState.COMPLETED) {
                    continue;
                }
                Choice choice = choose(course, context, required, levels, planned);
                if (choice.gain() > 0 && steps.size() + choice.chain().size() <= MAXIMUM_STEPS
                        && (best == null || better(choice, best, context))) {
                    best = choice;
                }
            }
            if (best == null) {
                break;
            }
            for (Course course : best.chain()) {
                List<String> first = course.requires().stream()
                        .map(catalog::get).filter(Objects::nonNull)
                        .map(Course::name).sorted().toList();
                add(course, first, required, levels, planned, steps);
            }
        }

        List<Target> targets = required.stream()
                .map(g -> new Target(g.skillId(), g.skill(), g.currentLevel(), g.requiredLevel(),
                        levels.getOrDefault(g.skillId(), 0), g.importance()))
                .toList();
        Double start = context.assessment().summary().score();
        Double projected = score(required, levels);
        return new Plan(steps, targets, start, projected, overview(steps, targets, start, projected));
    }

    private record Choice(List<Course> chain, int gain) {
    }

    /** The course with the advised courses it still needs, and what all of them close together. */
    private static Choice choose(Course course, LearningContext context, List<Gap> required,
                                 Map<Long, Integer> levels, Set<Long> planned) {
        List<Course> chain = new ArrayList<>(Prerequisites.unmet(course.id(), context.catalog(),
                other -> planned.contains(other.id())
                        || Prerequisites.met(other, context.stateOf(other.id()), levels)));
        // A course no longer offered can not be a step. The order is advice, so the plan goes on.
        chain.removeIf(c -> !c.active());
        chain.add(course);
        Map<Long, Integer> trial = new HashMap<>(levels);
        int gain = 0;
        for (Course step : chain) {
            gain += gain(step, required, trial);
            learn(step, trial);
        }
        // A target that closes nothing itself does not justify its prerequisites.
        Map<Long, Integer> before = new HashMap<>(levels);
        chain.subList(0, chain.size() - 1).forEach(step -> learn(step, before));
        return new Choice(chain, gain(course, required, before) > 0 ? gain : 0);
    }

    private static boolean better(Choice a, Choice b, LearningContext context) {
        // Points per course, compared without rounding: a.gain/a.size against b.gain/b.size.
        long left = (long) a.gain() * b.chain().size();
        long right = (long) b.gain() * a.chain().size();
        if (left != right) {
            return left > right;
        }
        if (a.gain() != b.gain()) {
            return a.gain() > b.gain();
        }
        Course x = a.chain().get(a.chain().size() - 1);
        Course y = b.chain().get(b.chain().size() - 1);
        boolean xAssigned = context.assigned().contains(x.id());
        if (xAssigned != context.assigned().contains(y.id())) {
            return xAssigned;
        }
        int byName = x.name().compareTo(y.name());
        return byName != 0 ? byName < 0 : x.id() < y.id();
    }

    private static void add(Course course, List<String> requiresFirst, List<Gap> required,
                            Map<Long, Integer> levels, Set<Long> planned, List<PlannedStep> steps) {
        if (!planned.add(course.id())) {
            return;
        }
        List<RecommendationRanker.Closing> closes = new ArrayList<>();
        for (Gap gap : required) {
            int current = levels.getOrDefault(gap.skillId(), 0);
            int reached = Math.min(course.teaches().getOrDefault(gap.skillId(), 0), gap.requiredLevel());
            if (reached > current) {
                closes.add(new RecommendationRanker.Closing(gap.skillId(), gap.skill(), current, reached,
                        gap.importance(), (reached - current) * gap.importance(), true));
            }
        }
        learn(course, levels);
        Double after = score(required, levels);
        String gained = closes.stream()
                .map(c -> c.skill() + " at level " + c.toLevel())
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
        String milestone = closes.isEmpty()
                ? "After step %d: ready for the courses that follow.".formatted(steps.size() + 1)
                : "After step %d: %s; gap score %s%%.".formatted(steps.size() + 1, gained,
                RecommendationRanker.plain(after));
        String outcome = closes.isEmpty()
                ? "Prepares for a later course."
                : "An approved certificate raises " + gained + ".";
        steps.add(new PlannedStep(course, closes, requiresFirst, closes.isEmpty(), after, milestone, outcome));
    }

    private static int gain(Course course, List<Gap> required, Map<Long, Integer> levels) {
        int points = 0;
        for (Gap gap : required) {
            int reached = Math.min(course.teaches().getOrDefault(gap.skillId(), 0), gap.requiredLevel());
            points += Math.max(0, reached - levels.getOrDefault(gap.skillId(), 0)) * gap.importance();
        }
        return points;
    }

    private static void learn(Course course, Map<Long, Integer> levels) {
        course.teaches().forEach((skill, level) -> levels.merge(skill, level, Math::max));
    }

    private static Double score(List<Gap> required, Map<Long, Integer> levels) {
        int missing = 0;
        int maximum = 0;
        for (Gap gap : required) {
            missing += Math.max(0, gap.requiredLevel() - levels.getOrDefault(gap.skillId(), 0)) * gap.importance();
            maximum += gap.requiredLevel() * gap.importance();
        }
        return maximum == 0 ? null : Math.round(missing * 1000.0 / maximum) / 10.0;
    }

    private static String overview(List<PlannedStep> steps, List<Target> targets, Double start, Double projected) {
        if (start == null) {
            return "No skill requirements apply, so there is nothing to plan.";
        }
        List<String> remaining = targets.stream()
                .filter(t -> t.projectedLevel() < t.requiredLevel())
                .map(Target::skill)
                .toList();
        if (steps.isEmpty()) {
            return remaining.isEmpty()
                    ? "Every skill requirement is already met."
                    : "No suitable course is available for: " + String.join(", ", remaining) + ".";
        }
        String text = "%d course(s). Completing them all, with approved certificates, would move the gap score from %s%% to %s%%."
                .formatted(steps.size(), RecommendationRanker.plain(start), RecommendationRanker.plain(projected));
        return remaining.isEmpty() ? text
                : text + " These courses do not fully cover: " + String.join(", ", remaining) + ".";
    }
}
