package com.saksham.Aistudyplatform.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Concrete date and time window between tomorrow and the day before the exam.
 */
public record StudyAvailableSlot(
        LocalDate studyDate,
        DayOfWeek dayOfWeek,
        LocalTime startTime,
        LocalTime endTime) {

    public static List<StudyAvailableSlot> expandSlots(
            LocalDate today,
            LocalDate examDate,
            List<StudyAvailabilityWindow> weeklyAvailability,
            int maxSlots) {
        if (today == null || examDate == null || weeklyAvailability == null || weeklyAvailability.isEmpty()
                || maxSlots <= 0) {
            return List.of();
        }

        List<StudyAvailabilityWindow> orderedWindows = weeklyAvailability.stream()
                .sorted(Comparator.comparing(StudyAvailabilityWindow::dayOfWeek)
                        .thenComparing(StudyAvailabilityWindow::startTime))
                .toList();

        List<StudyAvailableSlot> slots = new ArrayList<>();
        for (LocalDate date = today.plusDays(1); date.isBefore(examDate); date = date.plusDays(1)) {
            DayOfWeek dayOfWeek = date.getDayOfWeek();
            for (StudyAvailabilityWindow window : orderedWindows) {
                if (window.dayOfWeek() != dayOfWeek) {
                    continue;
                }
                slots.add(new StudyAvailableSlot(date, dayOfWeek, window.startTime(), window.endTime()));
                if (slots.size() >= maxSlots) {
                    return slots;
                }
            }
        }
        return slots;
    }
}
