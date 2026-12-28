package com.saksham.Aistudyplatform.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.ai.PlannerInputExtractor;
import com.saksham.Aistudyplatform.ai.TimetableImageExtractor;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerAvailability;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerExam;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerInputPayload;
import com.saksham.Aistudyplatform.dto.StudyAvailabilityWindow;
import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyPlanDetailsRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanExtractResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanTextRequest;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.InvalidStudyPlanException;
import com.saksham.Aistudyplatform.exception.StudyPlanPrerequisiteException;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;
import com.saksham.Aistudyplatform.exception.UnreadableTimetableImageException;

@Service
public class StudyPlanTextService {

    private final StudyContextService studyContextService;
    private final PlannerInputExtractor plannerInputExtractor;
    private final TimetableImageExtractor timetableImageExtractor;
    private final TimetableImageValidator timetableImageValidator;
    private final StudyPlanDraftService studyPlanDraftService;
    private final PdfTextExtractor pdfTextExtractor;

    public StudyPlanTextService(
            StudyContextService studyContextService,
            PlannerInputExtractor plannerInputExtractor,
            TimetableImageExtractor timetableImageExtractor,
            TimetableImageValidator timetableImageValidator,
            StudyPlanDraftService studyPlanDraftService,
            PdfTextExtractor pdfTextExtractor) {
        this.studyContextService = studyContextService;
        this.plannerInputExtractor = plannerInputExtractor;
        this.timetableImageExtractor = timetableImageExtractor;
        this.timetableImageValidator = timetableImageValidator;
        this.studyPlanDraftService = studyPlanDraftService;
        this.pdfTextExtractor = pdfTextExtractor;
    }

    public StudyPlanDraftResponse generateDraftFromText(StudyPlanTextRequest request) {
        return generateDraftFromExtracted(extractText(request), ownedContext());
    }

    public StudyPlanExtractResponse extractFromText(StudyPlanTextRequest request) {
        StudyContextSnapshot context = ownedContext();
        GeneratedPlannerInputPayload extracted = extractText(request, context);
        return toExtractResponse(extracted, context.topics());
    }

    public StudyPlanExtractResponse extractFromImage(String freeTimeText, MultipartFile image) {
        if (freeTimeText == null || freeTimeText.isBlank() || freeTimeText.length() > 2000) {
            throw new InvalidStudyPlanException("Free-time text is required");
        }
        StudyContextSnapshot context = ownedContext();
        if (isPdf(image)) {
            GeneratedPlannerInputPayload extracted = plannerInputExtractor.extract(
                    freeTimeText.trim(), pdfTimetableText(image), context.topics());
            return toExtractResponse(extracted, context.topics());
        }
        TimetableImageValidator.ValidatedTimetableImage validated = timetableImageValidator.validate(image);
        GeneratedPlannerInputPayload extracted = timetableImageExtractor.extract(
                freeTimeText.trim(), validated.bytes(), validated.mimeType(), context.topics());
        return toExtractResponse(extracted, context.topics());
    }

    private boolean isPdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return false;
        }
        try {
            byte[] bytes = file.getBytes();
            return bytes.length >= 4
                    && bytes[0] == '%'
                    && bytes[1] == 'P'
                    && bytes[2] == 'D'
                    && bytes[3] == 'F';
        } catch (Exception exception) {
            return false;
        }
    }

    private String pdfTimetableText(MultipartFile file) {
        if (file.getSize() > TimetableImageValidator.MAX_FILE_SIZE_BYTES) {
            throw new InvalidStudyPlanException("The timetable file is larger than the 10 MB limit");
        }
        try {
            List<SyllabusPageResponse> pages = pdfTextExtractor.extract(file, 20);
            String text = pages.stream()
                    .map(SyllabusPageResponse::getText)
                    .filter(pageText -> pageText != null && !pageText.isBlank())
                    .reduce((left, right) -> left + "\n" + right)
                    .orElse("")
                    .trim();
            if (text.isBlank()) {
                throw new UnreadableTimetableImageException("The timetable file could not be read");
            }
            return text.length() > 4000 ? text.substring(0, 4000) : text;
        } catch (SyllabusExtractionException exception) {
            throw new UnreadableTimetableImageException("The timetable file could not be read");
        }
    }

    public StudyPlanDraftResponse generateDraftFromDetails(StudyPlanDetailsRequest request) {
        GeneratedPlannerInputPayload details = new GeneratedPlannerInputPayload();
        details.setExams(request.exams());
        details.setWeeklyAvailability(request.weeklyAvailability());
        return generateDraftFromExtracted(details, ownedContext());
    }

    private StudyContextSnapshot ownedContext() {
        StudyContextSnapshot context = studyContextService.loadCurrentUserContext();
        if (context.topics().isEmpty()) {
            throw new StudyPlanPrerequisiteException("Add at least one topic before generating a study plan");
        }
        return context;
    }

    private GeneratedPlannerInputPayload extractText(StudyPlanTextRequest request) {
        return extractText(request, ownedContext());
    }

    private GeneratedPlannerInputPayload extractText(StudyPlanTextRequest request, StudyContextSnapshot context) {
        return plannerInputExtractor.extract(
                request.freeTimeText().trim(),
                request.timetableText().trim(),
                context.topics());
    }

    private StudyPlanDraftResponse generateDraftFromExtracted(
            GeneratedPlannerInputPayload extracted,
            StudyContextSnapshot context) {
        List<StudyAvailabilityWindow> availability = validatedAvailability(extracted);
        List<StudyTopicContext> matchedTopics = matchOwnedTopics(extracted, context.topics());
        LocalDate examDate = earliestExamDate(extracted);

        StudyContextSnapshot matchedContext = new StudyContextSnapshot(
                matchedTopics, context.syllabi(), context.quizAttempts());
        return studyPlanDraftService.generateDraft(
                new StudyPlanDraftRequest(examDate, availability), matchedContext);
    }

    private StudyPlanExtractResponse toExtractResponse(
            GeneratedPlannerInputPayload extracted,
            List<StudyTopicContext> ownedTopics) {
        List<String> issues = new ArrayList<>();
        try {
            validatedAvailability(extracted);
        } catch (InvalidStudyPlanException exception) {
            issues.add(exception.getMessage());
        }
        try {
            earliestExamDate(extracted);
        } catch (InvalidStudyPlanException exception) {
            issues.add(exception.getMessage());
        }
        try {
            matchOwnedTopics(extracted, ownedTopics);
        } catch (InvalidStudyPlanException exception) {
            issues.add(exception.getMessage());
        }
        return new StudyPlanExtractResponse(
                extracted.getExams() == null ? List.of() : extracted.getExams(),
                extracted.getWeeklyAvailability() == null ? List.of() : extracted.getWeeklyAvailability(),
                List.copyOf(issues));
    }

    private List<StudyAvailabilityWindow> validatedAvailability(GeneratedPlannerInputPayload extracted) {
        if (extracted == null || extracted.getWeeklyAvailability() == null
                || extracted.getWeeklyAvailability().isEmpty()) {
            throw new InvalidStudyPlanException("The free-time text did not include a usable study window");
        }
        List<StudyAvailabilityWindow> windows = new ArrayList<>();
        for (GeneratedPlannerAvailability window : extracted.getWeeklyAvailability()) {
            if (window == null || window.getDayOfWeek() == null || window.getStartTime() == null
                    || window.getEndTime() == null || !window.getEndTime().isAfter(window.getStartTime())) {
                throw new InvalidStudyPlanException("The free-time text included an invalid study window");
            }
            windows.add(new StudyAvailabilityWindow(
                    window.getDayOfWeek(), window.getStartTime(), window.getEndTime()));
        }
        return List.copyOf(windows);
    }

    private LocalDate earliestExamDate(GeneratedPlannerInputPayload extracted) {
        if (extracted.getExams() == null || extracted.getExams().isEmpty()) {
            throw new InvalidStudyPlanException("The timetable text did not include an exam");
        }
        LocalDate today = LocalDate.now();
        LocalDate earliest = null;
        for (GeneratedPlannerExam exam : extracted.getExams()) {
            if (exam == null || exam.getExamDate() == null || !exam.getExamDate().isAfter(today)) {
                throw new InvalidStudyPlanException("Each exam date must be a future date");
            }
            if (earliest == null || exam.getExamDate().isBefore(earliest)) {
                earliest = exam.getExamDate();
            }
        }
        return earliest;
    }

    private List<StudyTopicContext> matchOwnedTopics(
            GeneratedPlannerInputPayload extracted,
            List<StudyTopicContext> ownedTopics) {
        Map<Long, StudyTopicContext> matched = new LinkedHashMap<>();
        if (extracted.getExams() == null || extracted.getExams().isEmpty()) {
            throw new InvalidStudyPlanException("The timetable text did not include an exam");
        }
        for (GeneratedPlannerExam exam : extracted.getExams()) {
            if (exam == null || exam.getUnits() == null || exam.getUnits().isEmpty()) {
                throw new InvalidStudyPlanException("Each exam must list at least one unit");
            }
            for (String unit : exam.getUnits()) {
                StudyTopicContext topic = matchUnit(exam.getSubject(), unit, ownedTopics);
                matched.put(topic.topicId(), topic);
            }
        }
        return List.copyOf(matched.values());
    }

    private StudyTopicContext matchUnit(String subject, String unit, List<StudyTopicContext> ownedTopics) {
        String normalizedUnit = unit == null ? "" : unit.trim();
        String normalizedSubject = subject == null ? "" : subject.trim();
        if (normalizedUnit.isBlank()) {
            throw new InvalidStudyPlanException("Each exam must list at least one unit");
        }
        List<StudyTopicContext> subjectMatches = ownedTopics.stream()
                .filter(topic -> topic.subject().trim().equalsIgnoreCase(normalizedSubject)
                        && topic.topic().trim().equalsIgnoreCase(normalizedUnit))
                .toList();
        if (subjectMatches.size() == 1) {
            return subjectMatches.get(0);
        }
        List<StudyTopicContext> nameMatches = ownedTopics.stream()
                .filter(topic -> topic.topic().trim().equalsIgnoreCase(normalizedUnit))
                .toList();
        if (nameMatches.size() == 1) {
            return nameMatches.get(0);
        }
        throw new InvalidStudyPlanException(
                "The timetable unit \"" + normalizedUnit + "\" does not match one owned topic. Edit the typed text and try again.");
    }
}
