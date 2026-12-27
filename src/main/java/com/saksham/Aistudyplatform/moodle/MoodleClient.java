package com.saksham.Aistudyplatform.moodle;

import java.util.List;

public interface MoodleClient {

    MoodleSiteInfo getSiteInfo(String siteUrl, String token);

    List<MoodleCourseSummary> getUserCourses(String siteUrl, String token, long userId);

    List<MoodleSectionSummary> getCourseContents(String siteUrl, String token, long courseId);

    byte[] downloadFile(String siteUrl, String token, String fileUrl);
}
