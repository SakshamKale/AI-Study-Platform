package com.saksham.Aistudyplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class FlashcardRequest {
    @NotBlank
    @Size(max = FlashcardValidationConstants.FRONT_MAX)
    private String front;

    @NotBlank
    @Size(max = FlashcardValidationConstants.BACK_MAX)
    private String back;

    public String getFront() { return front; }
    public void setFront(String front) { this.front = front; }
    public String getBack() { return back; }
    public void setBack(String back) { this.back = back; }
}
