package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record MoodleConnectionCheckResponse(
        String siteUrl,
        String siteName,
        boolean ready,
        boolean downloadFiles,
        List<String> missingFunctions,
        String message) {
}
