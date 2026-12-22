package com.saksham.Aistudyplatform.dto;

public class SyllabusPageResponse {

    private final int pageNumber;
    private final String text;

    public SyllabusPageResponse(int pageNumber, String text) {
        this.pageNumber = pageNumber;
        this.text = text;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public String getText() {
        return text;
    }
}
