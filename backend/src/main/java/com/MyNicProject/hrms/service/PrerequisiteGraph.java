package com.MyNicProject.hrms.service;

import java.util.*;

/**
 * Finds loops in "course requires course" links: plain Java, no database. A loop
 * would mean that none of its courses could ever be started.
 */
public final class PrerequisiteGraph {

    private PrerequisiteGraph() {
    }

    /**
     * Whether giving {@code module} these prerequisites would form a loop.
     *
     * @param requires current links: module to the modules it requires. The module's
     *                 own current links are about to be replaced and do not matter.
     * @param proposed the complete new list for {@code module}
     * @return the loop, starting and ending with {@code module}, each entry requiring
     *         the next; empty if there is none
     */
    public static Optional<List<Long>> loop(Map<Long, ? extends Collection<Long>> requires, Long module,
                                            Collection<Long> proposed) {
        // Breadth first, so the shortest loop is reported. Sorted, so it is always the same one.
        Map<Long, Long> reachedFrom = new HashMap<>();
        Deque<Long> waiting = new ArrayDeque<>();
        for (Long first : new TreeSet<>(proposed)) {
            reachedFrom.put(first, module);
            waiting.add(first);
        }
        while (!waiting.isEmpty()) {
            Long current = waiting.remove();
            if (current.equals(module)) {
                return Optional.of(path(reachedFrom, module));
            }
            Collection<Long> next = requires.get(current);
            if (next == null) {
                continue;
            }
            for (Long required : new TreeSet<>(next)) {
                if (!reachedFrom.containsKey(required)) {
                    reachedFrom.put(required, current);
                    waiting.add(required);
                }
            }
        }
        return Optional.empty();
    }

    private static List<Long> path(Map<Long, Long> reachedFrom, Long module) {
        LinkedList<Long> path = new LinkedList<>();
        path.add(module);
        Long step = reachedFrom.get(module);
        while (!step.equals(module)) {
            path.addFirst(step);
            step = reachedFrom.get(step);
        }
        path.addFirst(module);
        return List.copyOf(path);
    }
}
