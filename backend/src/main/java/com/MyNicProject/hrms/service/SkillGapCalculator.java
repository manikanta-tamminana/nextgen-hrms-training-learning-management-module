package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.dto.OrganisationGapResponse;
import com.MyNicProject.hrms.dto.OrganisationGapResponse.DepartmentGap;
import com.MyNicProject.hrms.dto.OrganisationGapResponse.Person;
import com.MyNicProject.hrms.dto.OrganisationGapResponse.SkillTotal;
import com.MyNicProject.hrms.dto.OrganisationGapResponse.Totals;
import com.MyNicProject.hrms.dto.SkillGapResponse.Gap;
import com.MyNicProject.hrms.dto.SkillGapResponse.Summary;
import com.MyNicProject.hrms.dto.SkillProfileResponse.Line;
import com.MyNicProject.hrms.entity.SkillEvidence;

import java.util.*;

/**
 * Turns skill profile lines into gap scores. This is arithmetic, not a model: the
 * same data always gives the same result.
 *
 * <pre>
 * gap       = max(0, required level - current level)
 * gap score = sum(gap x importance) / sum(required level x importance) x 100
 * coverage  = required skills with a verified level or approved training / required skills x 100
 * </pre>
 *
 * A level above the requirement never offsets a gap elsewhere. A department or
 * organisation score is the average of its employees' scores, so each person
 * counts equally; people with nothing required of them are counted separately.
 */
public final class SkillGapCalculator {

    private static final Comparator<String> BY_NAME = String.CASE_INSENSITIVE_ORDER
            .thenComparing(Comparator.naturalOrder());

    private SkillGapCalculator() {
    }

    public record Assessment(Summary summary, List<Gap> skills) {
    }

    /** One employee going into the organisation figures. */
    public record Subject(String employeeId, String name, Long departmentId, String department, String jobRole,
                          Assessment assessment) {
    }

    /** Lines without a required level are ignored. Largest gaps come first. */
    public static Assessment assess(List<Line> lines) {
        List<Gap> gaps = lines.stream()
                .filter(line -> line.requiredLevel() != null)
                .map(SkillGapCalculator::gap)
                .sorted(Comparator.comparingInt(Gap::gapPoints).reversed()
                        .thenComparing(Comparator.comparingInt(Gap::importance).reversed())
                        .thenComparing(Gap::skill, BY_NAME))
                .toList();
        int points = gaps.stream().mapToInt(Gap::gapPoints).sum();
        int maximum = gaps.stream().mapToInt(Gap::maximumPoints).sum();
        int below = (int) gaps.stream().filter(g -> g.gap() > 0).count();
        int assessed = (int) gaps.stream().filter(g -> isAssessed(g.evidence())).count();
        Double score = percent(points, maximum);
        String explanation = score == null
                ? "No skill requirements apply, so there is no score."
                : "%d of %d weighted points are missing (%s%%). %d of %d required skills have been assessed."
                .formatted(points, maximum, plain(score), assessed, gaps.size());
        return new Assessment(new Summary(score, percent(assessed, gaps.size()), gaps.size(), below, assessed,
                points, maximum, explanation), gaps);
    }

    public static OrganisationGapResponse organisation(Collection<Subject> subjects) {
        Group everyone = new Group(null, null);
        Map<String, Group> departments = new HashMap<>();
        Map<Long, SkillGroup> skills = new HashMap<>();
        List<Person> people = new ArrayList<>();

        for (Subject subject : subjects) {
            everyone.add(subject.assessment());
            String key = subject.departmentId() == null ? "" : subject.departmentId().toString();
            departments.computeIfAbsent(key, k -> new Group(subject.departmentId(), subject.department()))
                    .add(subject.assessment());
            Summary summary = subject.assessment().summary();
            if (summary.score() != null) {
                people.add(new Person(subject.employeeId(), subject.name(), subject.department(),
                        subject.jobRole(), summary.score(), summary.gapPoints(), summary.skillsBelow(),
                        summary.coverage()));
            }
            for (Gap gap : subject.assessment().skills()) {
                skills.computeIfAbsent(gap.skillId(), id -> new SkillGroup(gap)).add(gap);
            }
        }

        people.sort(Comparator.comparingDouble(Person::score).reversed()
                .thenComparing(Comparator.comparingInt(Person::gapPoints).reversed())
                .thenComparing(Person::name, BY_NAME)
                .thenComparing(Person::employeeId));
        List<DepartmentGap> departmentRows = departments.values().stream()
                .map(Group::toDepartment)
                .sorted(Comparator.comparing(DepartmentGap::averageScore,
                                Comparator.nullsLast(Comparator.<Double>reverseOrder()))
                        .thenComparing(DepartmentGap::department, Comparator.nullsLast(BY_NAME)))
                .toList();
        List<SkillTotal> skillRows = skills.values().stream()
                .map(SkillGroup::toTotal)
                .sorted(Comparator.comparingInt(SkillTotal::gapPoints).reversed()
                        .thenComparing(Comparator.comparingInt(SkillTotal::employeesBelow).reversed())
                        .thenComparing(SkillTotal::skill, BY_NAME))
                .toList();
        return new OrganisationGapResponse(new Totals(everyone.employees, everyone.scored,
                everyone.employees - everyone.scored, everyone.averageScore(), everyone.coverage()),
                departmentRows, skillRows, people);
    }

    /** A percentage with one decimal place, or null when there is nothing to divide by. */
    static Double percent(long part, long whole) {
        return whole == 0 ? null : round(part * 100.0 / whole);
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }

    /** 45.0 is written as "45". */
    private static String plain(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }

    private static boolean isAssessed(SkillEvidence evidence) {
        return evidence == SkillEvidence.VERIFIED || evidence == SkillEvidence.TRAINING;
    }

    private static Gap gap(Line line) {
        int required = line.requiredLevel();
        int importance = line.importance();
        int missing = Math.max(0, required - line.currentLevel());
        SkillEvidence evidence = evidence(line);
        String basis = switch (evidence) {
            case VERIFIED -> "verified level " + line.currentLevel();
            case TRAINING -> "level " + line.currentLevel() + " from approved training";
            case SELF_ONLY -> "level 0, because a self-rating does not count";
            case UNASSESSED -> "level 0, because nothing has been assessed";
        };
        String explanation = "Needs level %d, current is %s. Gap %d x importance %d = %d of %d points."
                .formatted(required, basis, missing, importance, missing * importance, required * importance);
        return new Gap(line.skillId(), line.skill(), line.category(), required, line.currentLevel(), missing,
                importance, missing * importance, required * importance, evidence, line.selfLevel(),
                line.verifiedLevel(), line.trainingLevel(), line.trainingModule(), explanation);
    }

    private static SkillEvidence evidence(Line line) {
        Integer verified = line.verifiedLevel();
        Integer training = line.trainingLevel();
        if (verified != null && (training == null || verified >= training)) {
            return SkillEvidence.VERIFIED;
        }
        if (training != null) {
            return SkillEvidence.TRAINING;
        }
        return line.selfLevel() != null ? SkillEvidence.SELF_ONLY : SkillEvidence.UNASSESSED;
    }

    private static final class Group {
        private final Long departmentId;
        private final String department;
        private int employees;
        private int scored;
        private long required;
        private long assessed;
        /** Kept unrounded and sorted before adding, so the order of employees cannot change the average. */
        private final List<Double> ratios = new ArrayList<>();

        private Group(Long departmentId, String department) {
            this.departmentId = departmentId;
            this.department = department;
        }

        private void add(Assessment assessment) {
            Summary summary = assessment.summary();
            employees++;
            required += summary.requiredSkills();
            assessed += summary.assessedSkills();
            if (summary.maximumPoints() > 0) {
                scored++;
                ratios.add(summary.gapPoints() * 100.0 / summary.maximumPoints());
            }
        }

        private Double averageScore() {
            return ratios.isEmpty() ? null
                    : round(ratios.stream().sorted().mapToDouble(Double::doubleValue).sum() / ratios.size());
        }

        private Double coverage() {
            return percent(assessed, required);
        }

        private DepartmentGap toDepartment() {
            return new DepartmentGap(departmentId, department, employees, scored, employees - scored,
                    averageScore(), coverage());
        }
    }

    private static final class SkillGroup {
        private final Long id;
        private final String skill;
        private final String category;
        private int required;
        private int below;
        private int unassessed;
        private int points;

        private SkillGroup(Gap first) {
            this.id = first.skillId();
            this.skill = first.skill();
            this.category = first.category();
        }

        private void add(Gap gap) {
            required++;
            points += gap.gapPoints();
            if (gap.gap() > 0) {
                below++;
            }
            if (!isAssessed(gap.evidence())) {
                unassessed++;
            }
        }

        private SkillTotal toTotal() {
            return new SkillTotal(id, skill, category, required, below, unassessed, points,
                    percent(required - unassessed, required));
        }
    }
}
