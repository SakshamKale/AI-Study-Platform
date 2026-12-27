package com.saksham.Aistudyplatform.moodle;

import java.util.List;

public record MoodleSiteInfo(
        String siteName,
        boolean downloadFiles,
        List<String> functions) {
}
