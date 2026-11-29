package com.MyNicProject.hrms.learning;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two kinds of evidence about recommendation quality.
 *
 * <p>Relevance: invented employees, each with the courses a training officer would be
 * expected to pick, written down before looking at the ranking. Some deliberately
 * rest on judgement that a point count cannot capture. The labels are the
 * developer's own, so this measures agreement with stated expectations, not benefit
 * to real people.
 *
 * <p>Safety: rules that must hold for any data, checked on thousands of random cases.
 */
class RecommendationEvaluationTest {

    private record Case(String name, Scenario scenario, String best, Set<String> relevant) {
    }

    private static Scenario office() {
        return new Scenario()
                .course("Rules basics", "Rules", 2).course("Rules in depth", "Rules", 4)
                .course("Cyber awareness", "Security", 2).course("Security practice", "Security", 4)
                .course("Procurement", "Buying", 3).course("Records", "Records", 3)
                .course("Office tools", "Office", 3, "Records", 1);
    }

    private static List<Case> cases() {
        return List.of(
                new Case("one clear gap", office().need("Buying", 3, 0, 3),
                        "Procurement", Set.of("Procurement")),
                new Case("larger gap first", office().need("Rules", 4, 0, 3).need("Records", 1, 0, 1),
                        "Rules in depth", Set.of("Rules in depth", "Rules basics", "Records")),
                new Case("deeper course when far below", office().need("Rules", 4, 1, 3),
                        "Rules in depth", Set.of("Rules in depth", "Rules basics")),
                new Case("introduction when advised first", office().need("Rules", 4, 0, 3)
                        .requires("Rules in depth", "Rules basics"),
                        "Rules basics", Set.of("Rules basics", "Rules in depth")),
                new Case("advanced after the introduction", office().need("Rules", 4, 2, 3)
                        .requires("Rules in depth", "Rules basics").state("Rules basics", CourseState.COMPLETED),
                        "Rules in depth", Set.of("Rules in depth")),
                new Case("no course beyond the requirement", office().need("Security", 2, 0, 3),
                        "Cyber awareness", Set.of("Cyber awareness", "Security practice")),
                new Case("withdrawn course ignored", office().need("Security", 4, 0, 3)
                        .inactive("Security practice"), "Cyber awareness", Set.of("Cyber awareness")),
                new Case("two skills from one course", office().need("Office", 3, 0, 2).need("Records", 1, 0, 2),
                        "Office tools", Set.of("Office tools", "Records")),
                new Case("essential over useful, equal size", office().need("Buying", 3, 0, 3)
                        .need("Records", 3, 0, 1), "Procurement",
                        Set.of("Procurement", "Records", "Office tools")),
                new Case("essential gap against a bigger useful one (judgement)",
                        office().need("Security", 2, 1, 3).need("Records", 3, 0, 2),
                        "Cyber awareness", Set.of("Cyber awareness", "Security practice", "Records")),
                new Case("assigned course wins a tie", office().need("Buying", 3, 0, 2).need("Records", 3, 0, 2)
                        .assigned("Records"), "Records", Set.of("Records", "Procurement", "Office tools")),
                new Case("finish what is started (judgement)", office().need("Buying", 3, 0, 3)
                        .need("Records", 3, 1, 1).state("Records", CourseState.IN_PROGRESS),
                        "Records", Set.of("Records", "Procurement", "Office tools")),
                new Case("nothing to wait for while under review", office().need("Buying", 3, 0, 3)
                        .need("Records", 3, 0, 1).state("Procurement", CourseState.UNDER_REVIEW),
                        "Records", Set.of("Records", "Office tools", "Procurement")),
                new Case("correct a rejected certificate (judgement)", office().need("Security", 2, 0, 3)
                        .state("Cyber awareness", CourseState.CORRECTION_NEEDED),
                        "Cyber awareness", Set.of("Cyber awareness", "Security practice")),
                new Case("met skills ignored", office().need("Rules", 2, 3, 3).need("Office", 3, 1, 1),
                        "Office tools", Set.of("Office tools")));
    }

    @Test
    void agreesWithTheStatedExpectations() throws IOException {
        StringBuilder report = new StringBuilder("| Case | Expected first | Ranked first three | First correct |\n|---|---|---|---|\n");
        int firstCorrect = 0;
        double precision = 0;
        List<Case> cases = cases();
        for (Case c : cases) {
            var top = RecommendationRanker.rank(c.scenario().context()).recommendations().stream()
                    .limit(3).map(r -> r.course().name()).toList();
            boolean hit = !top.isEmpty() && top.get(0).equals(c.best());
            firstCorrect += hit ? 1 : 0;
            precision += (double) top.stream().filter(c.relevant()::contains).count() / top.size();
            report.append("| %s | %s | %s | %s |\n".formatted(c.name(), c.best(), String.join(", ", top),
                    hit ? "yes" : "**no**"));
        }
        double atOne = (double) firstCorrect / cases.size();
        double atThree = precision / cases.size();
        report.append("\nPrecision at 1: %d of %d (%.2f). Mean precision at 3: %.2f.\n"
                .formatted(firstCorrect, cases.size(), atOne, atThree));
        Files.writeString(Path.of("target", "recommendation-evaluation.md"), report);

        assertTrue(atOne >= 0.8, report.toString());
        assertTrue(atThree >= 0.9, report.toString());
    }

    @Test
    void keepsItsPromisesForAnyData() {
        Random random = new Random(20261129);
        for (int round = 0; round < 3000; round++) {
            Scenario scenario = random(random);
            LearningContext context = scenario.context(1);
            var result = RecommendationRanker.rank(context);
            var plan = RoadmapPlanner.plan(context);
            String where = "round " + round;

            // The order courses are loaded in changes nothing.
            LearningContext shuffled = scenario.context(round + 7);
            assertEquals(Scenario.names(result.recommendations()),
                    Scenario.names(RecommendationRanker.rank(shuffled).recommendations()), where);
            assertEquals(steps(plan), steps(RoadmapPlanner.plan(shuffled)), where);

            for (var ranked : result.recommendations()) {
                Course real = context.catalog().get(ranked.course().id());
                assertNotNull(real, where + ": a course that does not exist");
                assertTrue(real.active(), where);
                assertNotEquals(CourseState.COMPLETED, context.stateOf(real.id()), where);
                assertTrue(ranked.pointsClosed() > 0 && ranked.pointsClosed() <= Scenario.openPoints(context), where);
                assertTrue(ranked.score() > 0 && ranked.score() <= 100, where);
            }

            Set<Long> before = new HashSet<>();
            Map<Long, Integer> levels = new HashMap<>(context.levels());
            double score = plan.startScore() == null ? 0 : plan.startScore();
            assertTrue(plan.steps().size() <= RoadmapPlanner.MAXIMUM_STEPS, where);
            for (var step : plan.steps()) {
                Course course = step.course();
                assertTrue(course.active(), where);
                assertNotEquals(CourseState.COMPLETED, context.stateOf(course.id()), where);
                boolean started = context.stateOf(course.id()) != CourseState.NONE;
                if (!started) {
                    // Every offered prerequisite that is still unmet came earlier.
                    for (Course required : Prerequisites.unmet(course.id(), context.catalog(),
                            p -> before.contains(p.id())
                                    || Prerequisites.met(p, context.stateOf(p.id()), levels))) {
                        assertFalse(required.active(), where + ": " + course.name() + " before " + required.name());
                    }
                }
                assertTrue(before.add(course.id()), where + ": repeated course");
                course.teaches().forEach((skill, level) -> levels.merge(skill, level, Math::max));
                if (step.scoreAfter() != null) {
                    assertTrue(step.scoreAfter() <= score, where + ": the score went up");
                    score = step.scoreAfter();
                }
            }
        }
    }

    private static String steps(RoadmapPlanner.Plan plan) {
        return plan.steps().stream().map(s -> s.course().name()).collect(Collectors.joining(" > "));
    }

    private static Scenario random(Random random) {
        Scenario scenario = new Scenario();
        int skills = 1 + random.nextInt(5);
        for (int s = 0; s < skills; s++) {
            scenario.need("S" + s, 1 + random.nextInt(5), random.nextInt(6), 1 + random.nextInt(3));
        }
        int courses = random.nextInt(9);
        for (int c = 0; c < courses; c++) {
            List<Object> teaches = new ArrayList<>();
            for (int s = 0; s < skills; s++) {
                if (random.nextInt(3) == 0) {
                    teaches.add("S" + s);
                    teaches.add(1 + random.nextInt(5));
                }
            }
            scenario.course("C" + c, teaches.toArray());
            // Only earlier courses, so there are no loops.
            for (int earlier = 0; earlier < c; earlier++) {
                if (random.nextInt(6) == 0) {
                    scenario.requires("C" + c, "C" + earlier);
                }
            }
            if (random.nextInt(8) == 0) {
                scenario.inactive("C" + c);
            }
            if (random.nextInt(4) == 0) {
                scenario.state("C" + c, CourseState.values()[random.nextInt(CourseState.values().length)]);
            }
            if (random.nextInt(5) == 0) {
                scenario.assigned("C" + c);
            }
        }
        return scenario;
    }
}
