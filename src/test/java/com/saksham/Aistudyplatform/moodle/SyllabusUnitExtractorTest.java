package com.saksham.Aistudyplatform.moodle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class SyllabusUnitExtractorTest {

    @Test
    void extractsUnitsFromSyllabusModuleText() {
        List<MoodleSectionSummary> sections = List.of(new MoodleSectionSummary(
                1,
                0,
                "General",
                "",
                List.of(new MoodleModuleSummary(
                        9,
                        "Course Syllabus",
                        "resource",
                        "<p>Unit 1: Introduction</p><p>Unit 2: Object oriented design</p>",
                        "https://moodle.example.edu/mod/resource/view.php?id=9"))));

        SyllabusUnitExtractor.SyllabusUnitResult result = SyllabusUnitExtractor.extract(sections);

        assertEquals(List.of("Introduction", "Object oriented design"),
                result.units().stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
        assertEquals(List.of("unit:1", "unit:2"),
                result.units().stream().map(SyllabusUnitExtractor.SyllabusUnit::key).toList());
        assertEquals("", result.notice());
    }

    @Test
    void extractsUnitsFromASyllabusSectionSummary() {
        List<MoodleSectionSummary> sections = List.of(new MoodleSectionSummary(
                4,
                1,
                "Syllabus",
                "Unit I - Foundations\nUnit II - Collections",
                List.of()));

        SyllabusUnitExtractor.SyllabusUnitResult result = SyllabusUnitExtractor.extract(sections);

        assertEquals(List.of("Foundations", "Collections"),
                result.units().stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
    }

    @Test
    void doesNotTurnOrdinarySectionsIntoTopics() {
        List<MoodleSectionSummary> sections = List.of(
                new MoodleSectionSummary(1, 1, "Week 1", "Unit 1: Should not count", List.of(
                        new MoodleModuleSummary(2, "Lecture notes", "resource", "Unit 2: Also ignored", ""))));

        SyllabusUnitExtractor.SyllabusUnitResult result = SyllabusUnitExtractor.extract(sections);

        assertTrue(result.units().isEmpty());
        assertEquals("No syllabus was found, so no unit topics were created.", result.notice());
    }

    @Test
    void reportsSyllabusWithoutUnitLines() {
        List<MoodleSectionSummary> sections = List.of(new MoodleSectionSummary(
                1,
                0,
                "General",
                "",
                List.of(new MoodleModuleSummary(3, "Syllabus.pdf", "resource", "", ""))));

        SyllabusUnitExtractor.SyllabusUnitResult result = SyllabusUnitExtractor.extract(sections);

        assertTrue(result.units().isEmpty());
        assertTrue(result.notice().contains("Syllabus.pdf"));
        assertTrue(result.notice().contains("unit list is not in the Moodle text"));
    }
}
