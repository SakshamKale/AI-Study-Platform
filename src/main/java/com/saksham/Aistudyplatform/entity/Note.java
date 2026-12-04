package com.saksham.Aistudyplatform.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "notes")
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id", nullable = false)
    private Topic topic;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "key_concepts_json", nullable = false, columnDefinition = "TEXT")
    private String keyConceptsJson;

    @Column(name = "examples_json", nullable = false, columnDefinition = "TEXT")
    private String examplesJson;

    @Column(name = "practice_questions_json", nullable = false, columnDefinition = "TEXT")
    private String practiceQuestionsJson;

    @Column(columnDefinition = "TEXT")
    private String diagram;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NoteSource source;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    void setCreationTimestamps() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void setUpdateTimestamp() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Topic getTopic() { return topic; }
    public void setTopic(Topic topic) { this.topic = topic; }
    public AppUser getUser() { return user; }
    public void setUser(AppUser user) { this.user = user; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getKeyConceptsJson() { return keyConceptsJson; }
    public void setKeyConceptsJson(String keyConceptsJson) { this.keyConceptsJson = keyConceptsJson; }
    public String getExamplesJson() { return examplesJson; }
    public void setExamplesJson(String examplesJson) { this.examplesJson = examplesJson; }
    public String getPracticeQuestionsJson() { return practiceQuestionsJson; }
    public void setPracticeQuestionsJson(String practiceQuestionsJson) { this.practiceQuestionsJson = practiceQuestionsJson; }
    public String getDiagram() { return diagram; }
    public void setDiagram(String diagram) { this.diagram = diagram; }
    public NoteSource getSource() { return source; }
    public void setSource(NoteSource source) { this.source = source; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
