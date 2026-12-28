package com.saksham.Aistudyplatform.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class MoodleImportStartRequest {

    @NotBlank(message = "A Moodle site URL is required")
    @Size(max = 500, message = "Moodle site URL is too long")
    private String siteUrl;

    @NotBlank(message = "A Moodle access token is required")
    @Size(max = 128, message = "Moodle access token is too long")
    private String token;

    @NotEmpty(message = "Choose at least one Moodle course to import")
    @Size(max = 40, message = "Too many Moodle courses were selected")
    private List<@NotNull Long> courseIds;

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

    public List<Long> getCourseIds() {
        return courseIds;
    }

    public void setCourseIds(List<Long> courseIds) {
        this.courseIds = courseIds;
    }
}
