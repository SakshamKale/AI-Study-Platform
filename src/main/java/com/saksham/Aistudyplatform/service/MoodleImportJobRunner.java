package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.exception.MoodleUnavailableException;

@Service
public class MoodleImportJobRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(MoodleImportJobRunner.class);

    private final MoodleCourseImportService moodleCourseImportService;
    private final MoodleImportJobStore moodleImportJobStore;
    private final MoodleImportTokenHolder moodleImportTokenHolder;

    public MoodleImportJobRunner(
            MoodleCourseImportService moodleCourseImportService,
            MoodleImportJobStore moodleImportJobStore,
            MoodleImportTokenHolder moodleImportTokenHolder) {
        this.moodleCourseImportService = moodleCourseImportService;
        this.moodleImportJobStore = moodleImportJobStore;
        this.moodleImportTokenHolder = moodleImportTokenHolder;
    }

    @Async("moodleImportExecutor")
    public void run(long jobId, String email, String siteUrl) {
        String token = moodleImportTokenHolder.get(jobId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null, List.of()));
        try {
            if (token == null || token.isBlank()) {
                moodleImportJobStore.markInterrupted(jobId);
                return;
            }
            moodleImportJobStore.markRunning(jobId);
            MoodleConnectionCheckRequest request = new MoodleConnectionCheckRequest();
            request.setSiteUrl(siteUrl);
            request.setToken(token);
            MoodleCourseImportResponse response = moodleCourseImportService.importCourses(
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
            moodleImportJobStore.markCompleted(jobId, response.courses().size(), response.skipped());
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

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return "Moodle import failed";
        }
        return message;
    }
}
