package com.saksham.Aistudyplatform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class MoodleConnectionCheckRequest {

    @NotBlank(message = "A Moodle site URL is required")
    @Size(max = 500, message = "Moodle site URL is too long")
    private String siteUrl;

    @NotBlank(message = "A Moodle access token is required")
    @Size(max = 128, message = "Moodle access token is too long")
    private String token;

    public String getSiteUrl() {
        return siteUrl;
    }

    public void setSiteUrl(String siteUrl) {
        this.siteUrl = siteUrl;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }
}
