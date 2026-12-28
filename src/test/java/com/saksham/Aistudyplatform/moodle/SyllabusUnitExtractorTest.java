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

    @Test
    void extractsEachPracticalWhenPdfTextKeepsHeadingsOnOneLine() {
        List<SyllabusUnitExtractor.SyllabusUnit> units = SyllabusUnitExtractor.extractFromText(
                "OBJECT ORIENTED PROGRAMMING USING JAVA: PRACTICAL: All assignments should be performed. "
                        + "PRACTICAL NO.01 FUNDAMENTALS OF JAVA 4 HOURS a) Write a program based on the basics of Java "
                        + "PRACTICAL NO.02 STRING, STRING BUFFER, STRING BUILDER 2 HOURS a) Program for implementing string operations "
                        + "PRACTICAL NO.03 CLASS-OBJECT, METHODS, CONSTRUCTORS AND LAMBDA EXPRESSION 4 HOURS a) Write a program to create Class "
                        + "PRACTICAL NO.04 JAVA INHERITANCE 2 HOURS a) Program to implement all types of Inheritance "
                        + "PRACTICAL NO.05 STATIC, FINAL, SUPER AND THIS KEYWORD 2 HOURS a) Program to implement static keywords "
                        + "PRACTICAL NO.06 POLYMORPHISM 2 HOURS a) Program to implement polymorphism "
                        + "PRACTICAL NO.07 JAVA ABSTRACT CLASS AND INTERFACES 2 HOURS a) Write a program based on Abstract Class "
                        + "PRACTICAL NO.08 EXCEPTION HANDLING 2 HOURS a) Implement a program to handle different exceptions "
                        + "PRACTICAL NO.09 JAVA SWING 4 HOURS a) Write a program for multi threading "
                        + "PRACTICAL NO.10 PACKAGES AND COLLECTIONS 2 HOURS a) Implement a program to create own package "
                        + "PRACTICAL NO.11 FILE HANDLING 2 HOURS a) Write a program for file handling operations "
                        + "PRACTICAL NO.12 JAVA GENERICS 2 HOURS a) Implement various generic functions");

        assertEquals(12, units.size());
        assertEquals(
                List.of(
                        "FUNDAMENTALS OF JAVA",
                        "STRING, STRING BUFFER, STRING BUILDER",
                        "CLASS-OBJECT, METHODS, CONSTRUCTORS AND LAMBDA EXPRESSION",
                        "JAVA INHERITANCE",
                        "STATIC, FINAL, SUPER AND THIS KEYWORD",
                        "POLYMORPHISM",
                        "JAVA ABSTRACT CLASS AND INTERFACES",
                        "EXCEPTION HANDLING",
                        "JAVA SWING",
                        "PACKAGES AND COLLECTIONS",
                        "FILE HANDLING",
                        "JAVA GENERICS"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
        assertEquals(
                List.of(
                        "practical:01",
                        "practical:02",
                        "practical:03",
                        "practical:04",
                        "practical:05",
                        "practical:06",
                        "practical:07",
                        "practical:08",
                        "practical:09",
                        "practical:10",
                        "practical:11",
                        "practical:12"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::key).toList());
    }

    @Test
    void keepsPartBAndRepeatedPracticalNumbersAsSeparateTopics() {
        List<SyllabusUnitExtractor.SyllabusUnit> units = SyllabusUnitExtractor.extractFromText("""
                Practical No. 8: Exception Handling
                Practical 9: Java Swing
                Practical 9-Part B: Introduction to Java Swing
                Practical 9: Multithreading
                Practical 10: Packages and Collections
                """);

        assertEquals(5, units.size());
        assertEquals(
                List.of(
                        "Exception Handling",
                        "Java Swing",
                        "Introduction to Java Swing Part B",
                        "Multithreading",
                        "Packages and Collections"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::name).toList());
        assertEquals(
                List.of("practical:8", "practical:9", "practical:9:part-b", "practical:9:2", "practical:10"),
                units.stream().map(SyllabusUnitExtractor.SyllabusUnit::key).toList());
    }
}
