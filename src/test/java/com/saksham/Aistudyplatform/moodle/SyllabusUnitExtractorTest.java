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
        assertEquals("No syllabus was found, so no syllabus topics were created.", result.notice());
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
        assertTrue(result.notice().contains("topic list is not in the Moodle text"));
    }

    @Test
    void extractsPracticalNumberHeadingsFromSyllabusText() {
        List<SyllabusUnitExtractor.SyllabusUnit> units = SyllabusUnitExtractor.extractFromText("""
                Practical No. 8: Exception Handling In Java
                Practical 9 - Introduction to Java Swing
                Pr. No 10 Arrays
                """);

        assertEquals(
                List.of("Exception Handling In Java", "Introduction to Java Swing", "Arrays"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
        assertEquals(
                List.of("practical:8", "practical:9", "practical:10"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::key).toList());
    }

    @Test
    void extractsExperimentLabAndChapterHeadings() {
        List<SyllabusUnitExtractor.SyllabusUnit> units = SyllabusUnitExtractor.extractFromText("""
                Experiment 1: Classes and objects
                Lab 2 - Inheritance
                Chapter 3. Polymorphism
                """);

        assertEquals(
                List.of("Classes and objects", "Inheritance", "Polymorphism"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
        assertEquals(
                List.of("experiment:1", "lab:2", "chapter:3"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::key).toList());
    }

    @Test
    void usesNumberedHeadingsWhenTheSyllabusHasNoLabeledHeadings() {
        List<SyllabusUnitExtractor.SyllabusUnit> units = SyllabusUnitExtractor.extractFromText("""
                1. Introduction to OOP
                2) Classes and objects
                3. Inheritance
                """);

        assertEquals(
                List.of("Introduction to OOP", "Classes and objects", "Inheritance"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
        assertEquals(
                List.of("item:1", "item:2", "item:3"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::key).toList());
    }

    @Test
    void keepsNumberedLinesAsSubtopicsWhenLabeledHeadingsExist() {
        List<SyllabusUnitExtractor.SyllabusUnit> units = SyllabusUnitExtractor.extractFromText("""
                Unit 1: Introduction
                1. arrays
                2. loops
                Unit 2: Collections
                """);

        assertEquals(
                List.of("Introduction", "Collections"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
    }

    @Test
    void keepsUnitAndPracticalNumbersOnSeparateKeys() {
        List<SyllabusUnitExtractor.SyllabusUnit> units = SyllabusUnitExtractor.extractFromText("""
                Unit 1: Introduction
                Practical No 1: Hello World
                """);

        assertEquals(
                List.of("unit:1", "practical:1"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::key).toList());
    }
}
