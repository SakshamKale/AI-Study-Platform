package com.saksham.Aistudyplatform.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckResponse;
import com.saksham.Aistudyplatform.service.MoodleConnectionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/moodle")
public class MoodleController {

    private final MoodleConnectionService moodleConnectionService;

    public MoodleController(MoodleConnectionService moodleConnectionService) {
        this.moodleConnectionService = moodleConnectionService;
    }

    @PostMapping("/connection-check")
    public MoodleConnectionCheckResponse checkConnection(
            @Valid @RequestBody MoodleConnectionCheckRequest request) {
        return moodleConnectionService.check(request);
    }
}
