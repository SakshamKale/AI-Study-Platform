package com.saksham.Aistudyplatform.moodle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class SyllabusListedTopicExtractorTest {

    @Test
    void readsListedTopicsUnderTheSelectedUnitOnly() {
        String syllabus = """
                Unit 1: Introduction
                - arrays
                - loops
                Unit 2: Collections
                - lists
                - maps
                """;

        assertEquals(List.of("arrays", "loops"),
                SyllabusListedTopicExtractor.listedTopics("Introduction", syllabus));
    }

    @Test
    void returnsNoTopicsWhenTheUnitHeadingIsMissing() {
        assertEquals(List.of(), SyllabusListedTopicExtractor.listedTopics(
                "Introduction", "Unit 2: Collections\nlists"));
    }

    @Test
    void readsListedTopicsUnderAPracticalHeading() {
        String syllabus = """
                Practical No. 8: Exception Handling
                - try catch
                - throws
                Practical 9: Java Swing
                - JFrame
                """;

        assertEquals(List.of("try catch", "throws"),
                SyllabusListedTopicExtractor.listedTopics("Exception Handling", syllabus));
    }

    @Test
    void joinsWrappedPdfLinesIntoCompleteUnitContents() {
        String syllabus = """
                UNIT 1 REAL WORLD INTERACTION 05 HOURS
                Applications/Case Study: AI-driven gaming environments, Intelligent animation systems (AI-based
                motion capture).
                Contents: OpenGL as a State Machine, Display Points, Lines, and Polygons in OpenGL, OpenGL
                Geometric Drawing Primitives, Normal Vectors, Vertex Arrays, OpenGL Rendering Pipeline, OpenGL-
                Related Libraries, Basics of GLUT. Animations: Introduction, Animation Languages, Rendering
                pipeline.
                Self Study: AI-based game engines (Unity ML-Agents), GPU acceleration with NVIDIA CUDA for
                deep learning in graphics.
                Further Readings: AI-powered simulations in physics-based animation, Procedural content genera-
                tion using reinforcement learning.
                UNIT 2 GRAPHICAL USER INTERFACES AND MULTIMEDIA 05 HOURS
                Contents: Introduction, Pixel, Frame buffer.
                """;

        assertEquals(List.of(
                "Applications/Case Study: AI-driven gaming environments, Intelligent animation systems (AI-based motion capture).",
                "Contents: OpenGL as a State Machine, Display Points, Lines, and Polygons in OpenGL, OpenGL Geometric Drawing Primitives, Normal Vectors, Vertex Arrays, OpenGL Rendering Pipeline, OpenGL-Related Libraries, Basics of GLUT. Animations: Introduction, Animation Languages, Rendering pipeline.",
                "Self Study: AI-based game engines (Unity ML-Agents), GPU acceleration with NVIDIA CUDA for deep learning in graphics.",
                "Further Readings: AI-powered simulations in physics-based animation, Procedural content generation using reinforcement learning."),
                SyllabusListedTopicExtractor.listedTopics("REAL WORLD INTERACTION 05 HOURS", syllabus));
    }

    @Test
    void keepsSeparateShortTopicLinesAndStopsBeforeTextBooks() {
        String syllabus = """
                Unit 1: Introduction
                arrays
                loops
                Format No.: MITAOE/ACAD/002 Rev. No.: 1.0 Rev. Date: 01/07/2026
                3
                TEXT BOOKS
                1. Some book
                """;

        assertEquals(List.of("arrays", "loops"),
                SyllabusListedTopicExtractor.listedTopics("Introduction", syllabus));
    }
}
