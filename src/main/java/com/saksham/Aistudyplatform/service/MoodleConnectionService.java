package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckResponse;
import com.saksham.Aistudyplatform.moodle.MoodleClient;
import com.saksham.Aistudyplatform.moodle.MoodleSiteInfo;
import com.saksham.Aistudyplatform.moodle.MoodleUrlValidator;

@Service
public class MoodleConnectionService {

    static final List<String> REQUIRED_FUNCTIONS = List.of(
            "core_enrol_get_users_courses",
            "core_course_get_contents");

    private final MoodleUrlValidator moodleUrlValidator;
    private final MoodleClient moodleClient;

    public MoodleConnectionService(MoodleUrlValidator moodleUrlValidator, MoodleClient moodleClient) {
        this.moodleUrlValidator = moodleUrlValidator;
        this.moodleClient = moodleClient;
    }

    public MoodleConnectionCheckResponse check(MoodleConnectionCheckRequest request) {
        String siteUrl = moodleUrlValidator.validateAndNormalize(request.getSiteUrl());
        MoodleSiteInfo siteInfo = moodleClient.getSiteInfo(siteUrl, request.getToken());

        List<String> missingFunctions = new ArrayList<>();
        for (String required : REQUIRED_FUNCTIONS) {
            if (!siteInfo.functions().contains(required)) {
                missingFunctions.add(required);
            }
        }

        boolean ready = missingFunctions.isEmpty() && siteInfo.downloadFiles();
        return new MoodleConnectionCheckResponse(
                siteUrl,
                siteInfo.siteName(),
                ready,
                siteInfo.downloadFiles(),
                List.copyOf(missingFunctions),
                message(ready, missingFunctions, siteInfo.downloadFiles()));
    }

    private String message(boolean ready, List<String> missingFunctions, boolean downloadFiles) {
        if (ready) {
            return "Moodle connection is ready for a later course import.";
        }
        if (!missingFunctions.isEmpty() && !downloadFiles) {
            return "This Moodle token works, but the site has not enabled the required read functions or file downloads. Ask the Moodle administrator to allow course listing, course contents, and file downloads for this token.";
        }
        if (!missingFunctions.isEmpty()) {
            return "This Moodle token works, but the site has not enabled the required read functions. Ask the Moodle administrator to allow course listing and course contents for this token.";
        }
        return "This Moodle token works, but file downloads are not allowed. Ask the Moodle administrator to enable file downloads for this web-service token.";
    }
}
