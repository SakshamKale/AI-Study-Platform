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
}
