package com.MyNicProject.hrms.config;

import com.MyNicProject.hrms.repository.LearningRoadmapRepository;
import com.MyNicProject.hrms.repository.RecommendationRunRepository;
import com.MyNicProject.hrms.repository.WorkforceInsightRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Text that was still being written when the server stopped will never arrive, so
 * it is marked failed and can be requested again. Assumes a single server.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PendingAiRecovery implements ApplicationRunner {

    private final RecommendationRunRepository runs;
    private final LearningRoadmapRepository roadmaps;
    private final WorkforceInsightRepository insights;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String note = "Interrupted by a restart. Request it again";
        int total = runs.failPending(note) + roadmaps.failPending(note) + insights.failPending(note);
        if (total > 0) {
            log.warn("{} unfinished AI request(s) marked as failed.", total);
        }
    }
}
