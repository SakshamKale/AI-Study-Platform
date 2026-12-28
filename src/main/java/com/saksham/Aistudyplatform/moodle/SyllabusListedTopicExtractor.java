package com.saksham.Aistudyplatform.moodle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SyllabusListedTopicExtractor {

    private static final int MAX_TOPICS = 12;

    private SyllabusListedTopicExtractor() {
    }

    public static List<String> listedTopics(String unitName, String syllabusText) {
        if (unitName == null || unitName.isBlank() || syllabusText == null || syllabusText.isBlank()) {
            return List.of();
        }
        List<String> lines = SyllabusUnitExtractor.headingLines(syllabusText);
        boolean numberedHeadings = SyllabusUnitExtractor.usesNumberedHeadings(syllabusText);
        boolean inside = false;
        List<String> topics = new ArrayList<>();
        String wanted = unitName.trim().toLowerCase(Locale.ROOT);
        for (String line : lines) {
            if (isSectionHeading(line, numberedHeadings)) {
                if (inside) {
                    break;
                }
                if (line.toLowerCase(Locale.ROOT).contains(wanted)) {
                    inside = true;
                }
                continue;
            }
            if (!inside) {
                continue;
            }
            String topic = line.replaceFirst("^[-*•\\d.)\\s]+", "").trim();
            if (topic.isBlank() || topic.length() > 80) {
                continue;
            }
            topics.add(topic);
            if (topics.size() >= MAX_TOPICS) {
                break;
            }
        }
        return List.copyOf(topics);
    }

    private static boolean isSectionHeading(String line, boolean numberedHeadings) {
        return SyllabusUnitExtractor.isLabeledHeading(line)
                || (numberedHeadings && SyllabusUnitExtractor.isNumberedHeading(line));
    }
}
