package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public class NoteRequest {

    @NotBlank
    @Size(max = 200)
    private String title;

    @NotBlank
    @Size(max = 5000)
    private String summary;

    @NotEmpty
    @Size(max = 20)
    private List<@NotBlank @Size(max = 500) String> keyConcepts;

    @NotEmpty
    @Size(max = 20)
    private List<@NotBlank @Size(max = 500) String> examples;

    @NotEmpty
    @Size(max = 20)
    private List<@NotBlank @Size(max = 500) String> practiceQuestions;

    @Size(max = 10000)
    private String diagram;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public List<String> getKeyConcepts() { return keyConcepts; }
    public void setKeyConcepts(List<String> keyConcepts) { this.keyConcepts = keyConcepts; }
    public List<String> getExamples() { return examples; }
    public void setExamples(List<String> examples) { this.examples = examples; }
    public List<String> getPracticeQuestions() { return practiceQuestions; }
    public void setPracticeQuestions(List<String> practiceQuestions) { this.practiceQuestions = practiceQuestions; }
    public String getDiagram() { return diagram; }
    public void setDiagram(String diagram) { this.diagram = diagram; }
}
