package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.MoodleUnitTopicResponse;
import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.moodle.MoodleClient;
import com.saksham.Aistudyplatform.moodle.MoodleCourseSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSectionSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSiteInfo;
import com.saksham.Aistudyplatform.moodle.MoodleUrlValidator;
import com.saksham.Aistudyplatform.moodle.SyllabusUnitExtractor;
import com.saksham.Aistudyplatform.moodle.SyllabusUnitExtractor.SyllabusUnitResult;

@Service
public class MoodleCourseImportService {

    static final int MAX_COURSES = 40;

    private final MoodleUrlValidator moodleUrlValidator;
    private final MoodleClient moodleClient;
    private final MoodleCourseStore moodleCourseStore;
    private final MoodleUnitTopicService moodleUnitTopicService;
    private final MoodleFileImportService moodleFileImportService;

    public MoodleCourseImportService(
            MoodleUrlValidator moodleUrlValidator,
            MoodleClient moodleClient,
            MoodleCourseStore moodleCourseStore,
            MoodleUnitTopicService moodleUnitTopicService,
            MoodleFileImportService moodleFileImportService) {
        this.moodleUrlValidator = moodleUrlValidator;
        this.moodleClient = moodleClient;
        this.moodleCourseStore = moodleCourseStore;
        this.moodleUnitTopicService = moodleUnitTopicService;
        this.moodleFileImportService = moodleFileImportService;
    }

    public MoodleCourseImportResponse importCourses(MoodleConnectionCheckRequest request) {
        return importCourses(request, null);
    }

    public MoodleCourseImportResponse importCourses(
            MoodleConnectionCheckRequest request,
            MoodleImportProgress progress) {
        String siteUrl = moodleUrlValidator.validateAndNormalize(request.getSiteUrl());
        MoodleSiteInfo siteInfo = moodleClient.getSiteInfo(siteUrl, request.getToken());
        requireReadAccess(siteInfo);

        List<MoodleCourseSummary> courses = moodleClient.getUserCourses(
                siteUrl, request.getToken(), siteInfo.userId());
        List<MoodleCourseResponse> imported = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        int totalCourses = Math.min(courses.size(), MAX_COURSES);
        if (progress != null) {
            progress.onCoursesListed(totalCourses);
        }

        int index = 0;
        for (MoodleCourseSummary course : courses) {
            if (index >= MAX_COURSES) {
                skipped.add("Course limit reached. Remaining courses were not imported.");
                break;
            }
            index++;
            boolean contentsRead = true;
            List<MoodleSectionSummary> sections;
            try {
                sections = moodleClient.getCourseContents(siteUrl, request.getToken(), course.id());
            } catch (RuntimeException exception) {
                skipped.add(courseLabel(course) + ": course contents could not be read.");
                sections = List.of();
                contentsRead = false;
            }
            MoodleCourseResponse saved = moodleCourseStore.saveCourse(siteUrl, course, sections);
            MoodleFileImportService.MoodleFileImportResult files = contentsRead
                    ? moodleFileImportService.importFiles(
                            siteUrl,
                            request.getToken(),
                            saved.siteHost(),
                            saved.moodleCourseId(),
                            courseLabel(course),
                            sections,
                            siteInfo.downloadFiles())
                    : new MoodleFileImportService.MoodleFileImportResult(
                            moodleFileImportService.listFiles(saved.siteHost(), saved.moodleCourseId()),
                            "",
                            List.of());
            skipped.addAll(files.skipped());
            imported.add(withImportDetails(
                    saved,
                    unitTopicsFor(saved, sections, contentsRead, course, files.syllabusText(), skipped),
                    files.files()));
            if (progress != null) {
                progress.onCourseFinished(index, totalCourses, courseLabel(course));
            }
        }
        return new MoodleCourseImportResponse(List.copyOf(imported), List.copyOf(skipped));
    }

    public List<MoodleCourseResponse> listCourses() {
        return moodleCourseStore.listOwnedCourses().stream()
                .map(course -> withImportDetails(
                        course,
                        moodleUnitTopicService.listUnits(course.siteHost(), course.moodleCourseId()),
                        moodleFileImportService.listFiles(course.siteHost(), course.moodleCourseId())))
                .toList();
    }

    private List<MoodleUnitTopicResponse> unitTopicsFor(
            MoodleCourseResponse saved,
            List<MoodleSectionSummary> sections,
            boolean contentsRead,
            MoodleCourseSummary course,
            String syllabusFileText,
            List<String> skipped) {
        if (!contentsRead) {
            return moodleUnitTopicService.listUnits(saved.siteHost(), saved.moodleCourseId());
        }
        SyllabusUnitResult extraction = SyllabusUnitExtractor.extract(sections);
        List<com.saksham.Aistudyplatform.moodle.SyllabusUnitExtractor.SyllabusUnit> units = extraction.units();
        if (units.isEmpty() && syllabusFileText != null && !syllabusFileText.isBlank()) {
            units = SyllabusUnitExtractor.extractFromText(syllabusFileText);
        }
        if (units.isEmpty()) {
            skipped.add(courseLabel(course) + ": " + extraction.notice());
            return moodleUnitTopicService.listUnits(saved.siteHost(), saved.moodleCourseId());
        }
        moodleUnitTopicService.saveUnits(
                saved.siteHost(),
                saved.moodleCourseId(),
                saved.subjectName(),
                units);
        return moodleUnitTopicService.listUnits(saved.siteHost(), saved.moodleCourseId());
    }

    private MoodleCourseResponse withImportDetails(
            MoodleCourseResponse course,
            List<MoodleUnitTopicResponse> unitTopics,
            List<MoodleImportedFileResponse> files) {
        return new MoodleCourseResponse(
                course.id(),
                course.siteHost(),
                course.moodleCourseId(),
                course.subjectName(),
                course.shortName(),
                course.summary(),
                course.sections(),
                unitTopics,
                files);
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
