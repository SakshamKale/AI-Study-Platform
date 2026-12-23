package com.saksham.Aistudyplatform.dto;

import java.util.List;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public class QuizQuestionRequest {
    @NotBlank @Size(max = QuizValidationConstants.PROMPT_MAX)
    private String prompt;
    @NotEmpty @Size(min = QuizValidationConstants.OPTION_COUNT, max = QuizValidationConstants.OPTION_COUNT)
    private List<@NotBlank @Size(max = QuizValidationConstants.OPTION_MAX) String> options;
    @NotNull @Min(0) @Max(3)
    private Integer correctOptionIndex;
    @Size(max = QuizValidationConstants.EXPLANATION_MAX)
    private String explanation;

    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }
    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options; }
    public Integer getCorrectOptionIndex() { return correctOptionIndex; }
    public void setCorrectOptionIndex(Integer correctOptionIndex) { this.correctOptionIndex = correctOptionIndex; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}
