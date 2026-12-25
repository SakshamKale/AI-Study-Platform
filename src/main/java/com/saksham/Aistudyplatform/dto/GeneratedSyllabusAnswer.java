package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GeneratedSyllabusAnswer {

    @NotBlank
    @Size(max = 10000)
    private String answer;

    @NotNull
    @Size(max = 5)
    private List<Long> citedChunkIds;

    public String getAnswer() {
        return answer;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
    }

    public List<Long> getCitedChunkIds() {
        return citedChunkIds;
    }

    public void setCitedChunkIds(List<Long> citedChunkIds) {
        this.citedChunkIds = citedChunkIds;
    }
}
