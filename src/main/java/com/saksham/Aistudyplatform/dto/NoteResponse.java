package com.saksham.Aistudyplatform.dto;

import java.time.Instant;
import java.util.List;

import com.saksham.Aistudyplatform.entity.NoteSource;

public class NoteResponse {

    private final Long id;
    private final Long topicId;
    private final String title;
    private final String summary;
    private final List<String> keyConcepts;
    private final List<String> examples;
    private final List<String> practiceQuestions;
    private final String diagram;
    private final NoteSource source;
    private final Instant createdAt;
    private final Instant updatedAt;

    public NoteResponse(
            Long id,
            Long topicId,
            String title,
            String summary,
            List<String> keyConcepts,
            List<String> examples,
            List<String> practiceQuestions,
            String diagram,
            NoteSource source,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.topicId = topicId;
        this.title = title;
        this.summary = summary;
        this.keyConcepts = keyConcepts;
        this.examples = examples;
        this.practiceQuestions = practiceQuestions;
        this.diagram = diagram;
        this.source = source;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public Long getId() { return id; }
    public Long getTopicId() { return topicId; }
    public String getTitle() { return title; }
    public String getSummary() { return summary; }
    public List<String> getKeyConcepts() { return keyConcepts; }
    public List<String> getExamples() { return examples; }
    public List<String> getPracticeQuestions() { return practiceQuestions; }
    public String getDiagram() { return diagram; }
    public NoteSource getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
