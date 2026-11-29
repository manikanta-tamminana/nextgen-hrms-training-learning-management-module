package com.MyNicProject.hrms.dto;

import com.MyNicProject.hrms.entity.TextSource;
import com.MyNicProject.hrms.entity.WorkforceInsight;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @param facts    calculated figures, as they were when generated
 * @param findings conclusions, each saying whether rules or a model wrote it
 */
public record WorkforceInsightResponse(Long id, LocalDateTime createdAt, String generatedByName,
                                       NarrativeResponse ai, List<Fact> facts, List<Finding> findings) {

    public record Fact(String id, String statement) {
    }

    public record Finding(String title, String interpretation, String suggestedAction, List<String> factIds,
                          TextSource source) {
    }

    public static WorkforceInsightResponse from(WorkforceInsight insight) {
        return new WorkforceInsightResponse(insight.getId(), insight.getCreatedAt(),
                insight.getGeneratedBy().getName(), NarrativeResponse.of(insight.getAi(), null),
                insight.getFacts().stream().map(f -> new Fact(f.getFactId(), f.getStatement())).toList(),
                insight.getFindings().stream().map(f -> new Finding(f.getTitle(), f.getInterpretation(),
                        f.getSuggestedAction(), List.of(f.getFactIds().split(",")), f.getSource())).toList());
    }
}
