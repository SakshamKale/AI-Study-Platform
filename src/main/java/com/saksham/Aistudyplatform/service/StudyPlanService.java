package com.saksham.Aistudyplatform.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.StudyPlanResponse;
import com.saksham.Aistudyplatform.dto.StudyPlanSaveRequest;
import com.saksham.Aistudyplatform.dto.StudyPlanSessionData;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.StudyPlan;
import com.saksham.Aistudyplatform.entity.StudyPlanSession;
import com.saksham.Aistudyplatform.exception.InvalidStudyPlanException;
import com.saksham.Aistudyplatform.exception.StudyPlanNotFoundException;
import com.saksham.Aistudyplatform.exception.StudyPlanOwnerNotFoundException;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.StudyPlanRepository;

@Service
public class StudyPlanService {

    private final AppUserRepository appUserRepository;
    private final StudyPlanRepository studyPlanRepository;

    public StudyPlanService(AppUserRepository appUserRepository, StudyPlanRepository studyPlanRepository) {
        this.appUserRepository = appUserRepository;
        this.studyPlanRepository = studyPlanRepository;
    }

    @Transactional
    public StudyPlanResponse save(StudyPlanSaveRequest request) {
        validateSessionRules(request);
        String email = currentUserEmail();
        AppUser user = appUserRepository.findByEmail(email)
                .orElseThrow(StudyPlanOwnerNotFoundException::new);

        StudyPlan studyPlan = new StudyPlan();
        studyPlan.setUser(user);
        studyPlan.setExamDate(request.examDate());
        for (StudyPlanSessionData data : request.sessions()) {
            StudyPlanSession session = new StudyPlanSession();
            session.setStudyDate(data.studyDate());
            session.setStartTime(data.startTime());
            session.setEndTime(data.endTime());
            session.setTopicName(data.topicName().trim());
            session.setGoal(data.goal().trim());
            studyPlan.addSession(session);
        }

        return toResponse(studyPlanRepository.save(studyPlan));
    }

    @Transactional(readOnly = true)
    public List<StudyPlanResponse> listMine() {
        return studyPlanRepository.findByUserEmailOrderByCreatedAtDesc(currentUserEmail()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public StudyPlanResponse getMine(Long id) {
        return toResponse(findOwnedPlan(id));
    }

    @Transactional
    public void deleteMine(Long id) {
        studyPlanRepository.delete(findOwnedPlan(id));
    }

    private StudyPlan findOwnedPlan(Long id) {
        return studyPlanRepository.findByIdAndUserEmail(id, currentUserEmail())
                .orElseThrow(() -> new StudyPlanNotFoundException(id));
    }

    private void validateSessionRules(StudyPlanSaveRequest request) {
        LocalDate today = LocalDate.now();
        List<StudyPlanSessionData> sessions = request.sessions();
        for (StudyPlanSessionData session : sessions) {
            if (!session.studyDate().isAfter(today) || !session.studyDate().isBefore(request.examDate())) {
                throw new InvalidStudyPlanException("Study sessions must fall after today and before the exam date");
            }
            if (!session.endTime().isAfter(session.startTime())) {
                throw new InvalidStudyPlanException("Study session end time must be after start time");
            }
        }

        List<StudyPlanSessionData> ordered = sessions.stream()
                .sorted(java.util.Comparator.comparing(StudyPlanSessionData::studyDate)
                        .thenComparing(StudyPlanSessionData::startTime))
                .toList();
        for (int index = 1; index < ordered.size(); index++) {
            StudyPlanSessionData previous = ordered.get(index - 1);
            StudyPlanSessionData current = ordered.get(index);
            if (previous.studyDate().equals(current.studyDate())
                    && current.startTime().isBefore(previous.endTime())) {
                throw new InvalidStudyPlanException("Study plan sessions cannot overlap");
            }
        }
    }

    private StudyPlanResponse toResponse(StudyPlan plan) {
        List<StudyPlanSessionData> sessions = plan.getSessions().stream()
                .map(session -> new StudyPlanSessionData(
                        session.getStudyDate(),
                        session.getStartTime(),
                        session.getEndTime(),
                        session.getTopicName(),
                        session.getGoal()))
                .toList();
        return new StudyPlanResponse(plan.getId(), plan.getExamDate(), plan.getCreatedAt(), sessions);
    }

    private String currentUserEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
