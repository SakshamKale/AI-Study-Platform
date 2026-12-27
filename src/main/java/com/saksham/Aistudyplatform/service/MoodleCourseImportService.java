package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.moodle.MoodleClient;
import com.saksham.Aistudyplatform.moodle.MoodleCourseSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSectionSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSiteInfo;
import com.saksham.Aistudyplatform.moodle.MoodleUrlValidator;

@Service
public class MoodleCourseImportService {

    static final int MAX_COURSES = 40;

    private final MoodleUrlValidator moodleUrlValidator;
    private final MoodleClient moodleClient;
    private final MoodleCourseStore moodleCourseStore;

    public MoodleCourseImportService(
            MoodleUrlValidator moodleUrlValidator,
            MoodleClient moodleClient,
            MoodleCourseStore moodleCourseStore) {
        this.moodleUrlValidator = moodleUrlValidator;
        this.moodleClient = moodleClient;
        this.moodleCourseStore = moodleCourseStore;
    }

    public MoodleCourseImportResponse importCourses(MoodleConnectionCheckRequest request) {
        String siteUrl = moodleUrlValidator.validateAndNormalize(request.getSiteUrl());
        MoodleSiteInfo siteInfo = moodleClient.getSiteInfo(siteUrl, request.getToken());
        requireReadAccess(siteInfo);

        List<MoodleCourseSummary> courses = moodleClient.getUserCourses(
                siteUrl, request.getToken(), siteInfo.userId());
        List<MoodleCourseResponse> imported = new ArrayList<>();
        List<String> skipped = new ArrayList<>();

        int index = 0;
        for (MoodleCourseSummary course : courses) {
            if (index >= MAX_COURSES) {
                skipped.add("Course limit reached. Remaining courses were not imported.");
                break;
            }
            index++;
            List<MoodleSectionSummary> sections;
            try {
                sections = moodleClient.getCourseContents(siteUrl, request.getToken(), course.id());
            } catch (RuntimeException exception) {
                skipped.add(courseLabel(course) + ": course contents could not be read.");
                sections = List.of();
            }
            imported.add(moodleCourseStore.saveCourse(siteUrl, course, sections));
        }
        return new MoodleCourseImportResponse(List.copyOf(imported), List.copyOf(skipped));
    }

    public List<MoodleCourseResponse> listCourses() {
        return moodleCourseStore.listOwnedCourses();
    }

    private void requireReadAccess(MoodleSiteInfo siteInfo) {
        if (siteInfo.userId() <= 0) {
            throw new InvalidMoodleConnectionException("Moodle did not identify the connected user");
        }
        for (String required : MoodleConnectionService.REQUIRED_FUNCTIONS) {
            if (!siteInfo.functions().contains(required)) {
                throw new InvalidMoodleConnectionException(
                        "This Moodle token cannot list courses or read course contents");
            }
        }
    }

    private String courseLabel(MoodleCourseSummary course) {
        if (course.fullName() != null && !course.fullName().isBlank()) {
            return course.fullName().trim();
        }
        return "Moodle course " + course.id();
    }
}
