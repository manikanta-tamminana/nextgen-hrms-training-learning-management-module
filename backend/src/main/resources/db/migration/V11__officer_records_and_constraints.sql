-- 1. Reporting officers can create training records for employees.
-- Null means the record predates this column; it is treated as the employee's own.
ALTER TABLE training_record ADD COLUMN created_by VARCHAR(255) REFERENCES employee (employee_id);

-- 2. Rules the application already enforces, now also held by the database.
-- Each is added only where existing rows satisfy it, so no upgrade can fail on old data;
-- the application checks new records either way.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM training_record WHERE certificate_number IS NOT NULL
                   GROUP BY LOWER(certificate_number) HAVING COUNT(*) > 1) THEN
        CREATE UNIQUE INDEX uk_training_record_certificate_ci ON training_record (LOWER(certificate_number));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM training_record WHERE expiry_date IS NOT NULL
                   AND (issue_date IS NULL OR expiry_date < issue_date)) THEN
        ALTER TABLE training_record ADD CONSTRAINT training_record_dates_check
            CHECK (expiry_date IS NULL OR (issue_date IS NOT NULL AND expiry_date >= issue_date));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM training_record
                   WHERE approval_status = 'APPROVED' AND status <> 'COMPLETED') THEN
        ALTER TABLE training_record ADD CONSTRAINT training_record_approved_is_completed_check
            CHECK (approval_status <> 'APPROVED' OR status = 'COMPLETED');
    END IF;
END $$;

-- 3. Allowed values for the columns that drive behaviour. A new value needs a new migration.
ALTER TABLE recommendation
    ADD CONSTRAINT recommendation_status_check CHECK (status IN ('PROPOSED', 'APPROVED', 'REJECTED')),
    ADD CONSTRAINT recommendation_readiness_check CHECK (readiness IN
        ('READY', 'IN_PROGRESS', 'CORRECTION_NEEDED', 'NEEDS_PREREQUISITES', 'UNDER_REVIEW',
         'PREREQUISITE_UNAVAILABLE')),
    ADD CONSTRAINT recommendation_score_check CHECK (score BETWEEN 0 AND 100);

ALTER TABLE recommendation_run_gap
    ADD CONSTRAINT recommendation_gap_evidence_check
        CHECK (evidence IN ('VERIFIED', 'TRAINING', 'SELF_ONLY', 'UNASSESSED'));

ALTER TABLE recommendation_run
    ADD CONSTRAINT recommendation_run_ai_check CHECK
        (ai_status IN ('NOT_REQUESTED', 'PENDING', 'READY', 'FAILED', 'UNAVAILABLE')
         AND text_source IN ('RULES', 'AI', 'MOCK'));

ALTER TABLE learning_roadmap
    ADD CONSTRAINT learning_roadmap_status_check CHECK (status IN ('PROPOSED', 'APPROVED', 'REJECTED')),
    ADD CONSTRAINT learning_roadmap_ai_check CHECK
        (ai_status IN ('NOT_REQUESTED', 'PENDING', 'READY', 'FAILED', 'UNAVAILABLE')
         AND text_source IN ('RULES', 'AI', 'MOCK'));

ALTER TABLE workforce_insight
    ADD CONSTRAINT workforce_insight_ai_check CHECK
        (ai_status IN ('NOT_REQUESTED', 'PENDING', 'READY', 'FAILED', 'UNAVAILABLE')
         AND text_source IN ('RULES', 'AI', 'MOCK'));

ALTER TABLE workforce_insight_finding
    ADD CONSTRAINT workforce_finding_source_check CHECK (source IN ('RULES', 'AI', 'MOCK'));

ALTER TABLE ai_call
    ADD CONSTRAINT ai_call_feature_check CHECK (feature IN
        ('ASSISTANT', 'RECOMMENDATION_EXPLANATION', 'ROADMAP_NARRATIVE', 'WORKFORCE_INSIGHT')),
    ADD CONSTRAINT ai_call_outcome_check CHECK (outcome IN ('SUCCESS', 'FAILED', 'REJECTED', 'FALLBACK'));
