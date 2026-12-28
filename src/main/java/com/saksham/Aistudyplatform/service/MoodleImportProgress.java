package com.saksham.Aistudyplatform.service;

public interface MoodleImportProgress {

    void onCoursesListed(int totalCourses);

    void onCourseFinished(int completedCourses, int totalCourses, String courseLabel);
}
