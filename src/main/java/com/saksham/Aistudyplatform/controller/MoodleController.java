package com.saksham.Aistudyplatform.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.MoodleAvailableCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportJobResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportStartRequest;
import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.MoodleUnitWorkspaceResponse;
import com.saksham.Aistudyplatform.dto.NoteResponse;
import com.saksham.Aistudyplatform.dto.SyllabusChatRequest;
import com.saksham.Aistudyplatform.dto.SyllabusChatResponse;
import com.saksham.Aistudyplatform.service.MoodleConnectionService;
import com.saksham.Aistudyplatform.service.MoodleCourseDeleteService;
import com.saksham.Aistudyplatform.service.MoodleCourseImportService;
import com.saksham.Aistudyplatform.service.MoodleImportJobService;
import com.saksham.Aistudyplatform.service.MoodleUnitFileService;
import com.saksham.Aistudyplatform.service.MoodleUnitStudyService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/moodle")
public class MoodleController {

    private final MoodleConnectionService moodleConnectionService;
    private final MoodleCourseImportService moodleCourseImportService;
    private final MoodleImportJobService moodleImportJobService;
    private final MoodleUnitStudyService moodleUnitStudyService;
    private final MoodleUnitFileService moodleUnitFileService;
    private final MoodleCourseDeleteService moodleCourseDeleteService;

    public MoodleController(
            MoodleConnectionService moodleConnectionService,
            MoodleCourseImportService moodleCourseImportService,
            MoodleImportJobService moodleImportJobService,
            MoodleUnitStudyService moodleUnitStudyService,
            MoodleUnitFileService moodleUnitFileService,
            MoodleCourseDeleteService moodleCourseDeleteService) {
        this.moodleConnectionService = moodleConnectionService;
        this.moodleCourseImportService = moodleCourseImportService;
        this.moodleImportJobService = moodleImportJobService;
        this.moodleUnitStudyService = moodleUnitStudyService;
        this.moodleUnitFileService = moodleUnitFileService;
        this.moodleCourseDeleteService = moodleCourseDeleteService;
    }

    @PostMapping("/connection-check")
    public MoodleConnectionCheckResponse checkConnection(
            @Valid @RequestBody MoodleConnectionCheckRequest request) {
        return moodleConnectionService.check(request);
    }

    @PostMapping("/courses/available")
    public List<MoodleAvailableCourseResponse> listAvailableCourses(
            @Valid @RequestBody MoodleConnectionCheckRequest request) {
        return moodleCourseImportService.listAvailableCourses(request);
    }

    @PostMapping("/courses/import")
    public MoodleCourseImportResponse importCourses(
            @Valid @RequestBody MoodleImportStartRequest request) {
        return moodleCourseImportService.importSelectedCourses(request, null);
    }

    @PostMapping("/imports")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MoodleImportJobResponse startImport(
            @Valid @RequestBody MoodleImportStartRequest request) {
        return moodleImportJobService.start(request);
    }

    @GetMapping("/imports/{jobId}")
    public MoodleImportJobResponse getImport(@PathVariable long jobId) {
        return moodleImportJobService.get(jobId);
    }

    @GetMapping("/courses")
    public List<MoodleCourseResponse> listCourses() {
        return moodleCourseImportService.listCourses();
    }

    @DeleteMapping("/courses/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourse(@PathVariable long courseId) {
        moodleCourseDeleteService.deleteOwnedCourse(courseId);
    }

    @GetMapping("/units/{topicId}")
    public MoodleUnitWorkspaceResponse unitWorkspace(@PathVariable long topicId) {
        return moodleUnitStudyService.unitWorkspace(topicId);
    }

    @PostMapping(value = "/units/{topicId}/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MoodleImportedFileResponse uploadUnitFile(
            @PathVariable long topicId,
            @RequestPart("file") MultipartFile file) {
        return moodleUnitFileService.upload(topicId, file);
    }

    @PostMapping("/units/{topicId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse generateUnitNote(@PathVariable long topicId) {
        return moodleUnitStudyService.generateUnitNote(topicId);
    }

    @PostMapping("/units/{topicId}/chat")
    public SyllabusChatResponse askUnitQuestion(
            @PathVariable long topicId,
            @Valid @RequestBody SyllabusChatRequest request) {
        return moodleUnitStudyService.askUnitQuestion(topicId, request);
    }
}
