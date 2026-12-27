package com.saksham.Aistudyplatform.moodle;

public interface MoodleClient {

    MoodleSiteInfo getSiteInfo(String siteUrl, String token);
}
