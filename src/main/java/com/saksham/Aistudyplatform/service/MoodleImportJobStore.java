package com.saksham.Aistudyplatform.service;

import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.MoodleImportJobResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.MoodleImportJob;
import com.saksham.Aistudyplatform.exception.MoodleImportJobNotFoundException;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.MoodleImportJobRepository;

@Service
public class MoodleImportJobStore {

    static final List<String> ACTIVE_STATUSES = List.of("QUEUED", "RUNNING");

    private final MoodleImportJobRepository moodleImportJobRepository;
    private final AppUserRepository appUserRepository;

    public MoodleImportJobStore(
            MoodleImportJobRepository moodleImportJobRepository,
            AppUserRepository appUserRepository) {
        this.moodleImportJobRepository = moodleImportJobRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public MoodleImportJob create(String email, String siteHost) {
        AppUser user = appUserRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));
        MoodleImportJob job = new MoodleImportJob();
        job.setUser(user);
        job.setSiteHost(siteHost);
        job.setStatus("QUEUED");
        job.setProgressPercent(0);
        job.setCompletedCourses(0);
        job.setTotalCourses(0);
        job.setCurrentStep("Waiting to start");
        job.setImportedCount(0);
        job.setSkippedReport("");
        return moodleImportJobRepository.save(job);
    }

    @Transactional(readOnly = true)
    public boolean hasActiveJob(String email) {
        return moodleImportJobRepository.existsByUserEmailAndStatusIn(email, ACTIVE_STATUSES);
    }

    @Transactional
    public void markRunning(long jobId) {
        MoodleImportJob job = require(jobId);
        job.setStatus("RUNNING");
        job.setCurrentStep("Reading Moodle courses");
        moodleImportJobRepository.save(job);
    }

    @Transactional
    public void updateProgress(long jobId, int completedCourses, int totalCourses, String currentStep) {
        MoodleImportJob job = require(jobId);
        job.setCompletedCourses(completedCourses);
        job.setTotalCourses(totalCourses);
        job.setCurrentStep(limit(currentStep, 255));
        job.setProgressPercent(percent(completedCourses, totalCourses));
        moodleImportJobRepository.save(job);
    }

    @Transactional
    public void markCompleted(long jobId, int importedCount, List<String> skipped) {
        MoodleImportJob job = require(jobId);
        job.setStatus("COMPLETED");
        job.setImportedCount(importedCount);
        job.setCompletedCourses(Math.max(job.getCompletedCourses(), job.getTotalCourses()));
        job.setProgressPercent(100);
        job.setCurrentStep("Import finished");
        job.setSkippedReport(joinSkipped(skipped));
        job.setErrorMessage(null);
        moodleImportJobRepository.save(job);
    }

    @Transactional
    public void markFailed(long jobId, String message) {
        MoodleImportJob job = require(jobId);
        job.setStatus("FAILED");
        job.setCurrentStep("Import failed");
        job.setErrorMessage(limit(message, 255));
        moodleImportJobRepository.save(job);
    }

    @Transactional
    public void markInterrupted(long jobId) {
        MoodleImportJob job = require(jobId);
        if (!ACTIVE_STATUSES.contains(job.getStatus())) {
            return;
        }
        job.setStatus("INTERRUPTED");
        job.setCurrentStep("Import was interrupted");
        job.setErrorMessage("The import stopped before it finished. Start a new import to continue.");
        moodleImportJobRepository.save(job);
    }

    @Transactional
    public void interruptActiveJobs() {
        for (MoodleImportJob job : moodleImportJobRepository.findByStatusIn(ACTIVE_STATUSES)) {
            job.setStatus("INTERRUPTED");
            job.setCurrentStep("Import was interrupted");
            job.setErrorMessage("The import stopped before it finished. Start a new import to continue.");
            moodleImportJobRepository.save(job);
        }
    }

    @Transactional(readOnly = true)
    public MoodleImportJobResponse getOwned(long jobId, String email) {
        MoodleImportJob job = moodleImportJobRepository.findByIdAndUserEmail(jobId, email)
                .orElseThrow(() -> new MoodleImportJobNotFoundException(jobId));
        return toResponse(job);
    }

    @Transactional(readOnly = true)
    public String statusOf(long jobId) {
        return require(jobId).getStatus();
    }

    private MoodleImportJob require(long jobId) {
        return moodleImportJobRepository.findById(jobId)
                .orElseThrow(() -> new MoodleImportJobNotFoundException(jobId));
    }

    private MoodleImportJobResponse toResponse(MoodleImportJob job) {
        return new MoodleImportJobResponse(
                job.getId(),
                job.getStatus(),
                job.getProgressPercent(),
                job.getCompletedCourses(),
                job.getTotalCourses(),
                job.getCurrentStep(),
                job.getImportedCount(),
                splitSkipped(job.getSkippedReport()),
                job.getErrorMessage());
    }

    private int percent(int completed, int total) {
        if (total <= 0) {
            return 0;
        }
        return Math.min(99, (completed * 100) / total);
    }

    private String joinSkipped(List<String> skipped) {
        if (skipped == null || skipped.isEmpty()) {
            return "";
        }
        String joined = String.join("\n", skipped);
        return joined.length() <= 8000 ? joined : joined.substring(0, 8000);
    }

    private List<String> splitSkipped(String report) {
        if (report == null || report.isBlank()) {
            return List.of();
        }
        return Arrays.stream(report.split("\\R")).filter(line -> !line.isBlank()).toList();
    }

    private String limit(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
