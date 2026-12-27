package com.saksham.Aistudyplatform.moodle;

import java.util.List;

public record MoodleSiteInfo(
        String siteName,
        long userId,
        boolean downloadFiles,
        List<String> functions) {
}
