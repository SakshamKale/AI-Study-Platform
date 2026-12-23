package com.saksham.Aistudyplatform.dto;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

public class QuizAttemptRequest {
    @NotEmpty private List<@Valid QuizAnswerRequest> answers;
    public List<QuizAnswerRequest> getAnswers() { return answers; }
    public void setAnswers(List<QuizAnswerRequest> answers) { this.answers = answers; }
}
