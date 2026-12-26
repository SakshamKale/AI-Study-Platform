package com.saksham.Aistudyplatform.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class StudyPlanDraftRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    void acceptsFutureExamDateAndValidWeeklyAvailability() {
        StudyPlanDraftRequest request = new StudyPlanDraftRequest(
                LocalDate.now().plusDays(10),
                List.of(new StudyAvailabilityWindow(
                        DayOfWeek.MONDAY, LocalTime.of(17, 0), LocalTime.of(19, 0))));

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsPastExamDateAndMissingAvailabilityValues() {
        StudyPlanDraftRequest request = new StudyPlanDraftRequest(
                LocalDate.now().minusDays(1),
                List.of(new StudyAvailabilityWindow(null, null, null)));

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsAnEmptyAvailabilityList() {
        StudyPlanDraftRequest request = new StudyPlanDraftRequest(
                LocalDate.now().plusDays(10), List.of());

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsAvailabilityWindowWhoseEndIsNotAfterItsStart() {
        StudyPlanDraftRequest request = new StudyPlanDraftRequest(
                LocalDate.now().plusDays(10),
                List.of(new StudyAvailabilityWindow(
                        DayOfWeek.MONDAY, LocalTime.of(19, 0), LocalTime.of(17, 0))));

        assertFalse(validator.validate(request).isEmpty());
    }
}
