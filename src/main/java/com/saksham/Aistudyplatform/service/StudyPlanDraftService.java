package com.saksham.Aistudyplatform.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.ai.StudyPlanGenerator;
import com.saksham.Aistudyplatform.dto.GeneratedStudyPlanPayload;
import com.saksham.Aistudyplatform.dto.GeneratedStudyPlanSession;
import com.saksham.Aistudyplatform.dto.StudyAvailableSlot;
import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanSessionData;
import com.saksham.Aistudyplatform.dto.StudyPlanValidationConstants;
import com.saksham.Aistudyplatform.dto.StudyTopicContext;
import com.saksham.Aistudyplatform.exception.AiGenerationException;
import com.saksham.Aistudyplatform.exception.StudyPlanPrerequisiteException;

@Service
public class StudyPlanDraftService {

    private static final Logger LOGGER = LoggerFactory.getLogger(StudyPlanDraftService.class);

    private final StudyContextService studyContextService;
    private final StudyPlanGenerator studyPlanGenerator;

    public StudyPlanDraftService(StudyContextService studyContextService, StudyPlanGenerator studyPlanGenerator) {
        this.studyContextService = studyContextService;
        this.studyPlanGenerator = studyPlanGenerator;
    }

    public StudyPlanDraftResponse generateDraft(StudyPlanDraftRequest request) {
        return generateDraft(request, studyContextService.loadCurrentUserContext());
    }

    public StudyPlanDraftResponse generateDraft(StudyPlanDraftRequest request, StudyContextSnapshot context) {
        if (context.topics().isEmpty()) {
            throw new StudyPlanPrerequisiteException("Add at least one topic before generating a study plan");
        }

        LocalDate today = LocalDate.now();
        List<StudyAvailableSlot> availableSlots = StudyAvailableSlot.expandSlots(
                today,
                request.examDate(),
                request.weeklyAvailability(),
                StudyPlanValidationConstants.SESSION_MAX);
        if (availableSlots.isEmpty()) {
            throw new StudyPlanPrerequisiteException(
                    "No available study windows fall between tomorrow and your exam date");
        }

        GeneratedStudyPlanPayload generated = studyPlanGenerator.generate(request, context);
        List<StudyPlanSessionData> sessions;
        try {
            sessions = validateAndNormalizeSessions(request, context, generated, today);
        } catch (AiGenerationException validationError) {
            LOGGER.warn("Initial AI study plan failed validation ({}); requesting 1 repair attempt",
                    validationError.getMessage());
            GeneratedStudyPlanPayload repaired = studyPlanGenerator.generateWithFeedback(
                    request, context, generated, validationError.getMessage());
            sessions = validateAndNormalizeSessions(request, context, repaired, today);
        }

        return new StudyPlanDraftResponse(request.examDate(), sessions);
    }

    private List<StudyPlanSessionData> validateAndNormalizeSessions(
            StudyPlanDraftRequest request,
            StudyContextSnapshot context,
            GeneratedStudyPlanPayload generated,
            LocalDate today) {
        if (generated == null || generated.getSessions() == null || generated.getSessions().isEmpty()) {
            throw new AiGenerationException("AI service returned an empty study plan");
        }

        List<StudyPlanSessionData> normalized = new java.util.ArrayList<>();
        for (GeneratedStudyPlanSession session : generated.getSessions()) {
            if (session == null || session.getStudyDate() == null || session.getStartTime() == null
                    || session.getEndTime() == null || session.getSubject() == null || session.getTopic() == null) {
                throw new AiGenerationException("AI service returned an incomplete study session");
            }
            StudyTopicContext matchedTopic = findOwnedTopic(context.topics(), session.getSubject(), session.getTopic())
                    .orElseThrow(() -> new AiGenerationException(
                            "AI service returned a session for an unknown topic"));
            String topicLabel = matchedTopic.subject() + " — " + matchedTopic.topic();
            if (topicLabel.length() > 200) {
                throw new AiGenerationException("AI service returned a topic label that is too long");
            }
            if (session.getGoal() == null || session.getGoal().isBlank()) {
                throw new AiGenerationException("AI service returned a session without a study goal");
            }
            if (!session.getStudyDate().isAfter(today) || !session.getStudyDate().isBefore(request.examDate())) {
                throw new AiGenerationException("AI service returned a session outside the study date range");
            }
            if (!session.getEndTime().isAfter(session.getStartTime())) {
                throw new AiGenerationException("AI service returned an invalid study time range");
            }
            boolean fitsAvailability = request.weeklyAvailability().stream().anyMatch(window ->
                    window.dayOfWeek() == session.getStudyDate().getDayOfWeek()
                            && !session.getStartTime().isBefore(window.startTime())
                            && !session.getEndTime().isAfter(window.endTime()));
            if (!fitsAvailability) {
                throw new AiGenerationException("AI service returned a session outside the supplied availability");
            }

            normalized.add(new StudyPlanSessionData(
                    session.getStudyDate(),
                    session.getStartTime(),
                    session.getEndTime(),
                    topicLabel,
                    session.getGoal().trim()));
        }

        List<StudyPlanSessionData> ordered = normalized.stream()
                .sorted(Comparator.comparing(StudyPlanSessionData::studyDate)
                        .thenComparing(StudyPlanSessionData::startTime))
                .toList();
        for (int index = 1; index < ordered.size(); index++) {
            StudyPlanSessionData previous = ordered.get(index - 1);
            StudyPlanSessionData current = ordered.get(index);
            if (previous.studyDate().equals(current.studyDate()) && current.startTime().isBefore(previous.endTime())) {
                throw new AiGenerationException("AI service returned overlapping study sessions");
            }
        }
        return ordered;
    }

    private Optional<StudyTopicContext> findOwnedTopic(
            List<StudyTopicContext> topics,
            String subject,
            String topicName) {
        String normalizedSubject = subject.trim();
        String normalizedTopic = topicName.trim();
        return topics.stream()
                .filter(topic -> topic.subject().trim().equalsIgnoreCase(normalizedSubject)
                        && topic.topic().trim().equalsIgnoreCase(normalizedTopic))
                .findFirst();
    }
}
