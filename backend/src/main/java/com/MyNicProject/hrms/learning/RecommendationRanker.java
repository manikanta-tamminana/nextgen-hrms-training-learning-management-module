package com.MyNicProject.hrms.learning;

import com.MyNicProject.hrms.dto.SkillGapResponse.Gap;
import com.MyNicProject.hrms.entity.SkillEvidence;

import java.util.*;

/**
 * Ranks real courses by how much of a person's skill gap they close. No model is
 * involved: the same data always gives the same list.
 *
 * <pre>
 * closes(skill) = max(0, min(level taught, required level) - current level)
 * score         = sum(closes x importance) / sum(gap x importance) x 100
 * </pre>
 *
 * Left out: courses no longer offered, courses that close nothing and courses with
 * a valid certificate. Order: courses that can be worked on now come first, then
 * those with advised courses to take before, then those waiting for review, then
 * those whose advised course is no longer offered. Within each group the higher
 * score wins, then more essential skills, then already assigned, then name.
 */
public final class RecommendationRanker {

    public static final String FORMULA_VERSION = "recommendation-v1";
    public static final int MAXIMUM = 10;

    private RecommendationRanker() {
    }

    /** What one course adds to one skill. */
    public record Closing(Long skillId, String skill, int fromLevel, int toLevel, int importance, int points,
                          boolean assessed) {
    }

    public record Ranked(Course course, double score, int pointsClosed, Readiness readiness, boolean assigned,
                         List<String> requiresFirst, List<Closing> closes, String explanation) {
    }

    /**
     * @param bestCourseLevel the highest level any offered course teaches for this skill,
     *                        null if none teaches it
     */
    public record OpenGap(Gap gap, Integer bestCourseLevel) {
    }

    public record Result(List<Ranked> recommendations, List<OpenGap> gaps, String summary) {
    }

    public static Result rank(LearningContext context) {
        List<Gap> open = context.assessment().skills().stream().filter(g -> g.gap() > 0).toList();
        int total = context.assessment().summary().gapPoints();

        List<OpenGap> gaps = open.stream()
                .map(gap -> new OpenGap(gap, context.catalog().values().stream()
                        .filter(Course::active)
                        .map(c -> c.teaches().get(gap.skillId()))
                        .filter(Objects::nonNull)
                        .max(Integer::compare)
                        .orElse(null)))
                .toList();

        List<Ranked> ranked = context.catalog().values().stream()
                .filter(Course::active)
                .filter(course -> context.stateOf(course.id()) != CourseState.COMPLETED)
                .map(course -> assess(course, open, total, context))
                .filter(Objects::nonNull)
                .sorted(Comparator.<Ranked>comparingInt(r -> tier(r.readiness()))
                        .thenComparing(Comparator.comparingInt(Ranked::pointsClosed).reversed())
                        .thenComparing(Comparator.comparingLong(RecommendationRanker::essential).reversed())
                        .thenComparing(r -> !r.assigned())
                        .thenComparing(r -> r.course().name())
                        .thenComparing(r -> r.course().id()))
                .limit(MAXIMUM)
                .toList();
        return new Result(ranked, gaps, summarise(context, gaps, ranked));
    }

    private static Ranked assess(Course course, List<Gap> open, int total, LearningContext context) {
        List<Closing> closes = new ArrayList<>();
        for (Gap gap : open) {
            Integer taught = course.teaches().get(gap.skillId());
            if (taught == null) {
                continue;
            }
            int reached = Math.min(taught, gap.requiredLevel());
            int levels = reached - gap.currentLevel();
            if (levels > 0) {
                boolean assessed = gap.evidence() == SkillEvidence.VERIFIED
                        || gap.evidence() == SkillEvidence.TRAINING;
                closes.add(new Closing(gap.skillId(), gap.skill(), gap.currentLevel(), reached, gap.importance(),
                        levels * gap.importance(), assessed));
            }
        }
        if (closes.isEmpty()) {
            return null;
        }
        int points = closes.stream().mapToInt(Closing::points).sum();
        double score = Math.round(points * 1000.0 / total) / 10.0;
        List<Course> unmet = Prerequisites.unmet(course.id(), context.catalog(),
                other -> Prerequisites.met(other, context.stateOf(other.id()), context.levels()));
        Readiness readiness = switch (context.stateOf(course.id())) {
            case UNDER_REVIEW -> Readiness.UNDER_REVIEW;
            case IN_PROGRESS -> Readiness.IN_PROGRESS;
            case CORRECTION_NEEDED -> Readiness.CORRECTION_NEEDED;
            default -> unmet.isEmpty() ? Readiness.READY
                    : unmet.stream().allMatch(Course::active) ? Readiness.NEEDS_PREREQUISITES
                    : Readiness.PREREQUISITE_UNAVAILABLE;
        };
        // Once someone has started, earlier courses are no longer advice worth giving.
        boolean started = readiness == Readiness.UNDER_REVIEW || readiness == Readiness.IN_PROGRESS
                || readiness == Readiness.CORRECTION_NEEDED;
        List<String> first = started ? List.of() : unmet.stream().map(Course::name).toList();
        boolean assigned = context.assigned().contains(course.id());
        return new Ranked(course, score, points, readiness, assigned, first, closes,
                explain(closes, points, total, score, readiness, first, assigned));
    }

    private static int tier(Readiness readiness) {
        return switch (readiness) {
            case READY, IN_PROGRESS, CORRECTION_NEEDED -> 0;
            case NEEDS_PREREQUISITES -> 1;
            case UNDER_REVIEW -> 2;
            case PREREQUISITE_UNAVAILABLE -> 3;
        };
    }

    private static long essential(Ranked ranked) {
        return ranked.closes().stream().filter(c -> c.importance() == 3).count();
    }

    private static String explain(List<Closing> closes, int points, int total, double score, Readiness readiness,
                                  List<String> first, boolean assigned) {
        StringBuilder text = new StringBuilder("Raises ");
        for (int i = 0; i < closes.size(); i++) {
            Closing c = closes.get(i);
            if (i > 0) {
                text.append(i == closes.size() - 1 ? " and " : ", ");
            }
            text.append("%s from level %d to %d (%s)".formatted(c.skill(), c.fromLevel(), c.toLevel(),
                    importance(c.importance())));
        }
        text.append(", closing %d of %d gap points (%s%%).".formatted(points, total, plain(score)));
        switch (readiness) {
            case IN_PROGRESS -> text.append(" You have already started it.");
            case CORRECTION_NEEDED -> text.append(" Your certificate needs correction.");
            case UNDER_REVIEW -> text.append(" A certificate is waiting for review.");
            case PREREQUISITE_UNAVAILABLE -> text.append(" A course advised first is no longer offered.");
            default -> {
            }
        }
        if (!first.isEmpty()) {
            text.append(" Advised first: ").append(String.join(", ", first)).append('.');
        }
        if (assigned) {
            text.append(" It is already assigned.");
        }
        if (closes.stream().anyMatch(c -> !c.assessed())) {
            text.append(" Part of this gap has not been assessed, so confirm the current level first.");
        }
        return text.toString();
    }

    private static String summarise(LearningContext context, List<OpenGap> gaps, List<Ranked> ranked) {
        if (context.assessment().summary().score() == null) {
            return "No skill requirements apply, so nothing is recommended.";
        }
        if (gaps.isEmpty()) {
            return "Every skill requirement is met, so nothing is recommended.";
        }
        List<String> uncovered = gaps.stream()
                .filter(g -> g.bestCourseLevel() == null || g.bestCourseLevel() <= g.gap().currentLevel())
                .map(g -> g.gap().skill())
                .toList();
        List<String> partly = gaps.stream()
                .filter(g -> g.bestCourseLevel() != null && g.bestCourseLevel() > g.gap().currentLevel()
                        && g.bestCourseLevel() < g.gap().requiredLevel())
                .map(g -> g.gap().skill())
                .toList();
        StringBuilder text = new StringBuilder(context.assessment().summary().explanation());
        text.append(" %d course(s) can close part of the gap.".formatted(ranked.size()));
        if (!uncovered.isEmpty()) {
            text.append(" No suitable course available for: ").append(String.join(", ", uncovered)).append('.');
        }
        if (!partly.isEmpty()) {
            text.append(" Courses reach only part of the required level for: ")
                    .append(String.join(", ", partly)).append('.');
        }
        return text.toString();
    }

    static String importance(int importance) {
        return importance == 3 ? "essential" : importance == 2 ? "important" : "useful";
    }

    /** 45.0 is written as "45". */
    static String plain(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }
}
