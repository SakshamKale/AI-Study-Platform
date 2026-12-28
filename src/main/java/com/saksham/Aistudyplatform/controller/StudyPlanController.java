package com.saksham.Aistudyplatform.controller;

import org.springframework.http.HttpStatus;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.StudyPlanDetailsRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanExtractResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanSaveRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanTextRequest;
import com.saksham.Aistudyplatform.service.StudyPlanDraftService;
import com.saksham.Aistudyplatform.service.StudyPlanService;
import com.saksham.Aistudyplatform.service.StudyPlanTextService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/study-plans")
public class StudyPlanController {

    private final StudyPlanDraftService studyPlanDraftService;
    private final StudyPlanService studyPlanService;
    private final StudyPlanTextService studyPlanTextService;

    public StudyPlanController(
            StudyPlanDraftService studyPlanDraftService,
            StudyPlanService studyPlanService,
            StudyPlanTextService studyPlanTextService) {
        this.studyPlanDraftService = studyPlanDraftService;
        this.studyPlanService = studyPlanService;
        this.studyPlanTextService = studyPlanTextService;
    }

    @PostMapping("/draft")
    @ResponseStatus(HttpStatus.OK)
    public StudyPlanDraftResponse generateDraft(@Valid @RequestBody StudyPlanDraftRequest request) {
        return studyPlanDraftService.generateDraft(request);
    }

    @PostMapping("/from-text")
    @ResponseStatus(HttpStatus.OK)
    public StudyPlanDraftResponse generateDraftFromText(@Valid @RequestBody StudyPlanTextRequest request) {
        return studyPlanTextService.generateDraftFromText(request);
    }

    @PostMapping("/extract-text")
    public StudyPlanExtractResponse extractFromText(@Valid @RequestBody StudyPlanTextRequest request) {
        return studyPlanTextService.extractFromText(request);
    }

    @PostMapping(value = "/extract-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StudyPlanExtractResponse extractFromImage(
            @RequestParam String freeTimeText,
            @RequestPart("file") MultipartFile file) {
        return studyPlanTextService.extractFromImage(freeTimeText, file);
    }

    @PostMapping("/from-details")
    public StudyPlanDraftResponse generateDraftFromDetails(@Valid @RequestBody StudyPlanDetailsRequest request) {
        return studyPlanTextService.generateDraftFromDetails(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StudyPlanResponse save(@Valid @RequestBody StudyPlanSaveRequest request) {
        return studyPlanService.save(request);
    }

    @GetMapping
    public List<StudyPlanResponse> listMine() {
        return studyPlanService.listMine();
    }

    @GetMapping("/{id}")
    public StudyPlanResponse getMine(@PathVariable Long id) {
        return studyPlanService.getMine(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMine(@PathVariable Long id) {
        studyPlanService.deleteMine(id);
    }
}
