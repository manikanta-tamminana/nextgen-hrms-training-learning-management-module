package com.MyNicProject.hrms.learning;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RoadmapPlannerTest {

    private static List<String> order(RoadmapPlanner.Plan plan) {
        return plan.steps().stream().map(s -> s.course().name()).toList();
    }

    @Test
    void ordersCoursesAfterTheOnesAdvisedBeforeThem() {
        var context = new Scenario().need("Rules", 4, 2, 3).need("Security", 2, 0, 2)
                .course("Treasury", "Rules", 4).course("Financial basics", "Rules", 3).course("Cyber", "Security", 3)
                .requires("Treasury", "Financial basics").context();

        var plan = RoadmapPlanner.plan(context);

        assertEquals(List.of("Cyber", "Financial basics", "Treasury"), order(plan));
        // Of 16 required points (4x3 + 2x2): 10 are open, then 6, 3 and none.
        assertEquals(List.of(37.5, 18.8, 0.0),
                plan.steps().stream().map(RoadmapPlanner.PlannedStep::scoreAfter).toList());
        assertEquals(0.0, plan.projectedScore());
        assertEquals(0.0, plan.steps().get(2).scoreAfter());
        assertEquals(List.of("Financial basics"), plan.steps().get(2).requiresFirst());
        assertTrue(plan.steps().get(2).milestone().startsWith("After step 3: Rules at level 4"));
    }

    @Test
    void includesAPrerequisiteThatClosesNothingAndSaysSo() {
        var context = new Scenario().need("Rules", 4, 2, 3)
                .course("Orientation").course("Treasury", "Rules", 4).requires("Treasury", "Orientation").context();

        var plan = RoadmapPlanner.plan(context);

        assertEquals(List.of("Orientation", "Treasury"), order(plan));
        assertTrue(plan.steps().get(0).prerequisiteOnly());
        assertEquals("Prepares for a later course.", plan.steps().get(0).outcome());
    }

    @Test
    void doesNotTakePrerequisitesForACourseThatAddsNothing() {
        var context = new Scenario().need("Rules", 3, 0, 3)
                .course("Basics", "Rules", 3).course("Advanced", "Rules", 4).requires("Advanced", "Basics").context();

        assertEquals(List.of("Basics"), order(RoadmapPlanner.plan(context)));
    }

    @Test
    void startsWithWorkAlreadyUnderWayAndSkipsWhatIsDone() {
        var context = new Scenario().need("A", 3, 0, 1).need("B", 3, 0, 3).need("C", 2, 0, 2)
                .course("Course A", "A", 3).course("Course B", "B", 3).course("Course C", "C", 2)
                .state("Course A", CourseState.IN_PROGRESS).state("Course C", CourseState.COMPLETED).context();

        var plan = RoadmapPlanner.plan(context);

        assertEquals(List.of("Course A", "Course B"), order(plan));
        assertTrue(plan.overview().contains("These courses do not fully cover: C."));
    }

    @Test
    void goesOnWhenAnAdvisedCourseIsNoLongerOffered() {
        var context = new Scenario().need("Rules", 4, 0, 3)
                .course("Old basics", "Rules", 2).course("Treasury", "Rules", 4)
                .requires("Treasury", "Old basics").inactive("Old basics").context();

        assertEquals(List.of("Treasury"), order(RoadmapPlanner.plan(context)));
    }

    @Test
    void saysWhenThereIsNothingToPlan() {
        var uncovered = new Scenario().need("Rules", 4, 0, 3).context();
        var met = new Scenario().need("Rules", 2, 3, 3).context();

        assertEquals("No suitable course is available for: Rules.", RoadmapPlanner.plan(uncovered).overview());
        assertEquals("Every skill requirement is already met.", RoadmapPlanner.plan(met).overview());
    }
}
