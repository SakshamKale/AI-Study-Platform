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
        String[] lines = stripHtml(syllabusText).replace("\r\n", "\n").replace('\r', '\n').split("\n");
        boolean numberedHeadings = SyllabusUnitExtractor.usesNumberedHeadings(syllabusText);
        boolean inside = false;
        List<String> topics = new ArrayList<>();
        String wanted = unitName.trim().toLowerCase(Locale.ROOT);
        for (String rawLine : lines) {
            String line = rawLine.trim().replaceAll("\\s+", " ");
            if (line.isBlank()) {
                continue;
            }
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

    private static String stripHtml(String value) {
        return value
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|li|h[1-6]|tr)>", "\n")
                .replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&");
    }
}
