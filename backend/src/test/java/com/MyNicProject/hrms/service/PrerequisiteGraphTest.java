package com.MyNicProject.hrms.service;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Loop detection on its own: no Spring, no database. */
class PrerequisiteGraphTest {

    @Test
    void acceptsChainsAndSharedPrerequisites() {
        // 3 requires 2 and 4, which both require 1.
        Map<Long, Set<Long>> requires = Map.of(2L, Set.of(1L), 4L, Set.of(1L));

        assertTrue(PrerequisiteGraph.loop(requires, 3L, List.of(2L, 4L)).isEmpty());
        assertTrue(PrerequisiteGraph.loop(requires, 3L, List.of()).isEmpty());
        assertTrue(PrerequisiteGraph.loop(Map.of(), 1L, List.of(2L)).isEmpty());
    }

    @Test
    void reportsDirectAndIndirectLoops() {
        Map<Long, Set<Long>> requires = Map.of(2L, Set.of(1L), 3L, Set.of(2L));

        assertEquals(Optional.of(List.of(1L, 2L, 1L)), PrerequisiteGraph.loop(requires, 1L, List.of(2L)));
        assertEquals(Optional.of(List.of(1L, 3L, 2L, 1L)), PrerequisiteGraph.loop(requires, 1L, List.of(3L)));
        assertEquals(Optional.of(List.of(1L, 1L)), PrerequisiteGraph.loop(requires, 1L, List.of(1L)));
    }

    @Test
    void ignoresTheLinksBeingReplaced() {
        // 2 requires 1 today. Replacing that list with 3 removes the old link, so no loop remains.
        Map<Long, Set<Long>> requires = Map.of(2L, Set.of(1L), 1L, Set.of(3L));

        assertTrue(PrerequisiteGraph.loop(requires, 2L, List.of(3L)).isEmpty());
    }

    @Test
    void reportsTheShortestLoopAndCopesWithLongChains() {
        Map<Long, Set<Long>> requires = new HashMap<>();
        for (long id = 2; id <= 10_000; id++) {
            requires.put(id, Set.of(id - 1));
        }

        assertEquals(10_001, PrerequisiteGraph.loop(requires, 1L, List.of(10_000L)).orElseThrow().size());
        assertEquals(Optional.of(List.of(1L, 2L, 1L)),
                PrerequisiteGraph.loop(requires, 1L, List.of(10_000L, 2L)));
    }
}
