package com.saksham.Aistudyplatform.service;

import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class MoodleImportTokenHolder {

    private final ConcurrentHashMap<Long, String> tokens = new ConcurrentHashMap<>();

    public void put(long jobId, String token) {
        tokens.put(jobId, token);
    }

    public String get(long jobId) {
        return tokens.get(jobId);
    }

    public boolean contains(long jobId) {
        return tokens.containsKey(jobId);
    }

    public void discard(long jobId) {
        tokens.remove(jobId);
    }
}
