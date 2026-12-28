package com.saksham.Aistudyplatform.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.ai.PlannerInputExtractor;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerAvailability;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerExam;
import com.saksham.Aistudyplatform.dto.GeneratedPlannerInputPayload;
import com.saksham.Aistudyplatform.dto.StudyAvailabilityWindow;
import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanTextRequest;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.exception.InvalidStudyPlanException;
import com.saksham.Aistudyplatform.exception.StudyPlanPrerequisiteException;

@Service
public class StudyPlanTextService {

    private final StudyContextService studyContextService;
    private final PlannerInputExtractor plannerInputExtractor;
    private final StudyPlanDraftService studyPlanDraftService;

    public StudyPlanTextService(
            StudyContextService studyContextService,
            PlannerInputExtractor plannerInputExtractor,
            StudyPlanDraftService studyPlanDraftService) {
        this.studyContextService = studyContextService;
        this.plannerInputExtractor = plannerInputExtractor;
        this.studyPlanDraftService = studyPlanDraftService;
    }

    public StudyPlanDraftResponse generateDraftFromText(StudyPlanTextRequest request) {
        StudyContextSnapshot context = studyContextService.loadCurrentUserContext();
        if (context.topics().isEmpty()) {
            throw new StudyPlanPrerequisiteException("Add at least one topic before generating a study plan");
        }

        GeneratedPlannerInputPayload extracted = plannerInputExtractor.extract(
                request.freeTimeText().trim(),
                request.timetableText().trim(),
                context.topics());
        List<StudyAvailabilityWindow> availability = validatedAvailability(extracted);
        List<StudyTopicContext> matchedTopics = matchOwnedTopics(extracted, context.topics());
        LocalDate examDate = earliestExamDate(extracted);

        StudyContextSnapshot matchedContext = new StudyContextSnapshot(
                matchedTopics, context.syllabi(), context.quizAttempts());
        return studyPlanDraftService.generateDraft(
                new StudyPlanDraftRequest(examDate, availability), matchedContext);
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
        for (GeneratedPlannerExam exam : extracted.getExams()) {
            if (exam.getUnits() == null || exam.getUnits().isEmpty()) {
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
