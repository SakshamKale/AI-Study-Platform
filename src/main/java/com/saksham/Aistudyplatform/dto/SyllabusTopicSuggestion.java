package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class SyllabusTopicSuggestion {

    @NotBlank
    @Size(max = 200)
    private String topic;

    @NotEmpty
    @Size(max = 100)
    private List<@Min(1) Integer> pageNumbers;

    public SyllabusTopicSuggestion() {
    }

    public SyllabusTopicSuggestion(String topic, List<Integer> pageNumbers) {
        this.topic = topic;
        this.pageNumbers = List.copyOf(pageNumbers);
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public List<Integer> getPageNumbers() {
        return pageNumbers;
    }

    public void setPageNumbers(List<Integer> pageNumbers) {
        this.pageNumbers = pageNumbers;
    }
}
