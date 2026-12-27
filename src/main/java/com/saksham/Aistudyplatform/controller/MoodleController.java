package com.saksham.Aistudyplatform.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.service.MoodleConnectionService;
import com.saksham.Aistudyplatform.service.MoodleCourseImportService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/moodle")
public class MoodleController {

    private final MoodleConnectionService moodleConnectionService;
    private final MoodleCourseImportService moodleCourseImportService;

    public MoodleController(
            MoodleConnectionService moodleConnectionService,
            MoodleCourseImportService moodleCourseImportService) {
        this.moodleConnectionService = moodleConnectionService;
        this.moodleCourseImportService = moodleCourseImportService;
    }

    @PostMapping("/connection-check")
    public MoodleConnectionCheckResponse checkConnection(
            @Valid @RequestBody MoodleConnectionCheckRequest request) {
        return moodleConnectionService.check(request);
    }

    @PostMapping("/courses/import")
    public MoodleCourseImportResponse importCourses(
            @Valid @RequestBody MoodleConnectionCheckRequest request) {
        return moodleCourseImportService.importCourses(request);
    }

    @GetMapping("/courses")
    public List<MoodleCourseResponse> listCourses() {
        return moodleCourseImportService.listCourses();
    }
}
