package com.saksham.Aistudyplatform.dto;

import java.util.List;

public class SyllabusChatResponse {

    private final String answer;
    private final List<SyllabusCitation> citations;

    public SyllabusChatResponse(String answer, List<SyllabusCitation> citations) {
        this.answer = answer;
        this.citations = List.copyOf(citations);
    }

    public String getAnswer() {
        return answer;
    }

    public List<SyllabusCitation> getCitations() {
        return citations;
    }
}
