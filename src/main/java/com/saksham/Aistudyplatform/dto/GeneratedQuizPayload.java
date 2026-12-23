package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GeneratedQuizPayload {
    @NotBlank
    @Size(max = QuizValidationConstants.TITLE_MAX)
    private String title;

    @NotEmpty
    @Size(min = QuizValidationConstants.QUESTION_MIN, max = QuizValidationConstants.QUESTION_MAX)
    private List<@NotNull @Valid QuizQuestionRequest> questions;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<QuizQuestionRequest> getQuestions() { return questions; }
    public void setQuestions(List<QuizQuestionRequest> questions) { this.questions = questions; }
}
