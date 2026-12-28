package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportStartRequest;
import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.MoodleUnitTopicResponse;
import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.exception.MoodleUnavailableException;

@Service
public class MoodleImportJobRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(MoodleImportJobRunner.class);

    private final MoodleCourseImportService moodleCourseImportService;
    private final MoodleUnitStudyService moodleUnitStudyService;
    private final MoodleImportJobStore moodleImportJobStore;
    private final MoodleImportTokenHolder moodleImportTokenHolder;

    public MoodleImportJobRunner(
            MoodleCourseImportService moodleCourseImportService,
            MoodleUnitStudyService moodleUnitStudyService,
            MoodleImportJobStore moodleImportJobStore,
            MoodleImportTokenHolder moodleImportTokenHolder) {
        this.moodleCourseImportService = moodleCourseImportService;
        this.moodleUnitStudyService = moodleUnitStudyService;
        this.moodleImportJobStore = moodleImportJobStore;
        this.moodleImportTokenHolder = moodleImportTokenHolder;
    }

    @Async("moodleImportExecutor")
    public void run(long jobId, String email, String siteUrl, List<Long> courseIds) {
        String token = moodleImportTokenHolder.get(jobId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null, List.of()));
        try {
            if (token == null || token.isBlank()) {
                moodleImportJobStore.markInterrupted(jobId);
                return;
            }
            moodleImportJobStore.markRunning(jobId);
            MoodleImportStartRequest request = new MoodleImportStartRequest();
            request.setSiteUrl(siteUrl);
            request.setToken(token);
            request.setCourseIds(courseIds);
            MoodleCourseImportResponse response = moodleCourseImportService.importSelectedCourses(
                    request,
                    new MoodleImportProgress() {
                        @Override
                        public void onCoursesListed(int totalCourses) {
                            moodleImportJobStore.updateProgress(jobId, 0, totalCourses, "Importing courses");
                        }

                        @Override
                        public void onCourseFinished(int completedCourses, int totalCourses, String courseLabel) {
                            moodleImportJobStore.updateProgress(
                                    jobId,
                                    completedCourses,
                                    totalCourses,
                                    "Imported " + courseLabel);
                        }
                    });
            request.setToken(null);
            List<String> skipped = new ArrayList<>(response.skipped());
            moodleImportJobStore.updateProgress(
                    jobId,
                    response.courses().size(),
                    response.courses().size(),
                    "Generating unit notes");
            skipped.addAll(generateUnitNotes(response.courses()));
            moodleImportJobStore.markCompleted(jobId, response.courses().size(), skipped);
        } catch (InvalidMoodleConnectionException | MoodleUnavailableException exception) {
            LOGGER.warn("Moodle import job {} failed", jobId);
            moodleImportJobStore.markFailed(jobId, safeMessage(exception));
        } catch (RuntimeException exception) {
            LOGGER.warn("Moodle import job {} failed: {}", jobId, exception.getClass().getSimpleName());
            moodleImportJobStore.markFailed(jobId, "Moodle import failed");
        } finally {
            moodleImportTokenHolder.discard(jobId);
            SecurityContextHolder.clearContext();
        }
    }

    private List<String> generateUnitNotes(List<MoodleCourseResponse> courses) {
        List<String> skipped = new ArrayList<>();
        for (MoodleCourseResponse course : courses) {
            if (course.unitTopics() == null) {
                continue;
            }
            if (!hasTeacherNotes(course)) {
                continue;
            }
            for (MoodleUnitTopicResponse unit : course.unitTopics()) {
                try {
                    moodleUnitStudyService.generateUnitNoteIfMissing(unit.topicId());
                } catch (RuntimeException exception) {
                    skipped.add(course.subjectName() + ": unit note for " + unit.name() + " could not be generated.");
                }
            }
        }
        return skipped;
    }

    private boolean hasTeacherNotes(MoodleCourseResponse course) {
        if (course.files() == null) {
            return false;
        }
        for (MoodleImportedFileResponse file : course.files()) {
            if (file != null && "REFERENCE".equals(file.role())) {
                return true;
            }
        }
        return false;
    }

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return "Moodle import failed";
        }
        return message;
    }
}
