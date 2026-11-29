package com.MyNicProject.hrms.learning;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.MyNicProject.hrms.learning.Scenario.names;
import static org.junit.jupiter.api.Assertions.*;

/** The ranking rules on their own. Expected values are worked out by hand. */
class RecommendationRankerTest {

    /** The documented example: 10 points open, 6 in rules and 4 in security. */
    private static Scenario example() {
        return new Scenario()
                .need("Rules", 4, 2, 3)
                .need("Procurement", 3, 3, 2)
                .need("Security", 2, 0, 2)
                .course("Treasury", "Rules", 4)
                .course("Cyber", "Security", 3)
                .course("Financial basics", "Rules", 3)
                .course("Buying", "Procurement", 5);
    }

    @Test
    void ranksByTheShareOfTheGapACourseCloses() {
        var result = RecommendationRanker.rank(example().context());

        assertEquals(List.of("Treasury", "Cyber", "Financial basics"), names(result.recommendations()));
        assertEquals(List.of(60.0, 40.0, 30.0),
                result.recommendations().stream().map(RecommendationRanker.Ranked::score).toList());
        // Levels beyond the requirement do not count: security needs 2, the course teaches 3.
        var cyber = result.recommendations().get(1).closes().get(0);
        assertEquals(2, cyber.toLevel());
        assertEquals(4, cyber.points());
        assertEquals("Raises Rules from level 2 to 4 (essential), closing 6 of 10 gap points (60%).",
                result.recommendations().get(0).explanation());
    }

    @Test
    void putsCoursesThatCanBeStartedBeforeThoseThatShouldWait() {
        var result = RecommendationRanker.rank(example().requires("Treasury", "Financial basics").context());

        assertEquals(List.of("Cyber", "Financial basics", "Treasury"), names(result.recommendations()));
        var treasury = result.recommendations().get(2);
        assertEquals(Readiness.NEEDS_PREREQUISITES, treasury.readiness());
        assertEquals(List.of("Financial basics"), treasury.requiresFirst());
        assertEquals(60.0, treasury.score(), "advice changes the order, not the score");
    }

    @Test
    void treatsAPrerequisiteAsMetByCertificateOrByLevel() {
        var certified = example().requires("Treasury", "Financial basics")
                .state("Financial basics", CourseState.COMPLETED).context();
        var skilled = new Scenario().need("Rules", 4, 3, 3)
                .course("Treasury", "Rules", 4).course("Financial basics", "Rules", 3)
                .requires("Treasury", "Financial basics").context();

        assertEquals(Readiness.READY, RecommendationRanker.rank(certified).recommendations().get(0).readiness());
        assertEquals(Readiness.READY, RecommendationRanker.rank(skilled).recommendations().get(0).readiness());
    }

    @Test
    void listsEveryUnmetPrerequisiteInTheOrderToTakeThem() {
        var context = example().course("Orientation").requires("Financial basics", "Orientation")
                .requires("Treasury", "Financial basics").context();

        var treasury = RecommendationRanker.rank(context).recommendations().stream()
                .filter(r -> r.course().name().equals("Treasury")).findFirst().orElseThrow();

        assertEquals(List.of("Orientation", "Financial basics"), treasury.requiresFirst());
    }

    @Test
    void saysWhenAnAdvisedCourseIsNoLongerOffered() {
        var context = example().requires("Treasury", "Financial basics").inactive("Financial basics").context();

        var last = RecommendationRanker.rank(context).recommendations().get(1);

        assertEquals("Treasury", last.course().name());
        assertEquals(Readiness.PREREQUISITE_UNAVAILABLE, last.readiness());
    }

    @Test
    void leavesOutCompletedAndWithdrawnCoursesAndShowsWorkUnderWay() {
        var context = example().state("Cyber", CourseState.COMPLETED).inactive("Treasury")
                .state("Financial basics", CourseState.UNDER_REVIEW).context();

        var result = RecommendationRanker.rank(context);

        assertEquals(List.of("Financial basics"), names(result.recommendations()));
        assertEquals(Readiness.UNDER_REVIEW, result.recommendations().get(0).readiness());
    }

    @Test
    void reportsGapsNoCourseCanCloseInsteadOfInventingOne() {
        var context = new Scenario().need("Rules", 5, 1, 3).need("Drafting", 3, 0, 2)
                .course("Treasury", "Rules", 4).context();

        var result = RecommendationRanker.rank(context);

        assertTrue(result.summary().contains("No suitable course available for: Drafting."));
        assertTrue(result.summary().contains("Courses reach only part of the required level for: Rules."));
        assertNull(result.gaps().stream().filter(g -> g.gap().skill().equals("Drafting")).findFirst()
                .orElseThrow().bestCourseLevel());
    }

    @Test
    void recommendsNothingWhenThereIsNothingToClose() {
        var met = new Scenario().need("Rules", 2, 4, 3).course("Treasury", "Rules", 5).context();
        var none = new Scenario().course("Treasury", "Rules", 5).context();

        assertTrue(RecommendationRanker.rank(met).recommendations().isEmpty());
        assertTrue(RecommendationRanker.rank(met).summary().startsWith("Every skill requirement is met"));
        assertTrue(RecommendationRanker.rank(none).summary().startsWith("No skill requirements apply"));
    }

    @Test
    void breaksTiesTowardsEssentialThenAssignedCourses() {
        var context = new Scenario().need("A", 2, 0, 3).need("B", 3, 0, 2)
                .course("Essential", "A", 2).course("Broad", "B", 3)
                .course("Zulu", "A", 1).course("Alpha", "A", 1).assigned("Zulu").context();

        var result = RecommendationRanker.rank(context);

        assertEquals(List.of("Essential", "Broad", "Zulu", "Alpha"), names(result.recommendations()));
    }
}
