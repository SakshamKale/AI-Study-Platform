package com.saksham.Aistudyplatform.service;

import java.net.URI;
import java.util.List;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.MoodleImportJobResponse;
import com.saksham.Aistudyplatform.dto.MoodleImportStartRequest;
import com.saksham.Aistudyplatform.entity.MoodleImportJob;
import com.saksham.Aistudyplatform.exception.MoodleImportAlreadyRunningException;
import com.saksham.Aistudyplatform.moodle.MoodleUrlValidator;

@Service
public class MoodleImportJobService {

    private final MoodleUrlValidator moodleUrlValidator;
    private final MoodleImportJobStore moodleImportJobStore;
    private final MoodleImportTokenHolder moodleImportTokenHolder;
    private final MoodleImportJobRunner moodleImportJobRunner;

    public MoodleImportJobService(
            MoodleUrlValidator moodleUrlValidator,
            MoodleImportJobStore moodleImportJobStore,
            MoodleImportTokenHolder moodleImportTokenHolder,
            MoodleImportJobRunner moodleImportJobRunner) {
        this.moodleUrlValidator = moodleUrlValidator;
        this.moodleImportJobStore = moodleImportJobStore;
        this.moodleImportTokenHolder = moodleImportTokenHolder;
        this.moodleImportJobRunner = moodleImportJobRunner;
    }

    public MoodleImportJobResponse start(MoodleImportStartRequest request) {
        String email = currentEmail();
        String siteUrl = moodleUrlValidator.validateAndNormalize(request.getSiteUrl());
        if (moodleImportJobStore.hasActiveJob(email)) {
            throw new MoodleImportAlreadyRunningException();
        }
        MoodleImportJob job = moodleImportJobStore.create(email, URI.create(siteUrl).getHost());
        moodleImportTokenHolder.put(job.getId(), request.getToken());
        request.setToken(null);
        moodleImportJobRunner.run(job.getId(), email, siteUrl, List.copyOf(request.getCourseIds()));
        return moodleImportJobStore.getOwned(job.getId(), email);
    }

    public MoodleImportJobResponse get(long jobId) {
        String email = currentEmail();
        MoodleImportJobResponse response = moodleImportJobStore.getOwned(jobId, email);
        if (("QUEUED".equals(response.status()) || "RUNNING".equals(response.status()))
                && !moodleImportTokenHolder.contains(jobId)) {
            moodleImportJobStore.markInterrupted(jobId);
            return moodleImportJobStore.getOwned(jobId, email);
        }
        return response;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void interruptJobsLeftByRestart() {
        moodleImportJobStore.interruptActiveJobs();
    }

    private String currentEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
