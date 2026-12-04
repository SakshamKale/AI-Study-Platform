package com.saksham.Aistudyplatform.dto;

public class TopicResponse {

    private Long id;
    private String subject;
    private String topic;
    private boolean important;

    public TopicResponse(Long id, String subject, String topic, boolean important) {
        this.id = id;
        this.subject = subject;
        this.topic = topic;
        this.important = important;
    }

    public Long getId() {
        return id;
    }

    public String getSubject() {
        return subject;
    }

    public String getTopic() {
        return topic;
    }

    public boolean isImportant() {
        return important;
    }
}
