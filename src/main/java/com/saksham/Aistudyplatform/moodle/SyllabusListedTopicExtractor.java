package com.saksham.Aistudyplatform.moodle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SyllabusListedTopicExtractor {

    private static final int MAX_TOPICS = 12;
    private static final int WRAP_LINE_LENGTH = 72;
    private static final int MAX_TOPIC_LENGTH = 2000;
    private static final Pattern PAGE_FOOTER = Pattern.compile(
            "(?i)^(?:format\\s*no\\.?\\s*:.*|\\d{1,3})$");
    private static final Pattern END_SECTION = Pattern.compile(
            "(?i)^(?:text\\s*books?|reference\\s*books?|course\\s*outcomes?|course\\s*objectives?)\\b.*");
    private static final Pattern LABELED_BLOCK = Pattern.compile(
            "(?i)^(?:applications?(?:/case\\s*study)?|contents?|self\\s*study|further\\s*readings?|"
                    + "case\\s*study)\\s*:.*");
    private static final Pattern LIST_ITEM = Pattern.compile("^[-*•]|^(?:\\d{1,2}[.)]\\s+)");

    private SyllabusListedTopicExtractor() {
    }

    public static List<String> listedTopics(String unitName, String syllabusText) {
        if (unitName == null || unitName.isBlank() || syllabusText == null || syllabusText.isBlank()) {
            return List.of();
        }
        List<String> lines = SyllabusUnitExtractor.headingLines(syllabusText);
        boolean numberedHeadings = SyllabusUnitExtractor.usesNumberedHeadings(syllabusText);
        boolean inside = false;
        List<String> unitLines = new ArrayList<>();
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
            if (isEndSection(line)) {
                break;
            }
            if (isPageFooter(line)) {
                continue;
            }
            unitLines.add(line);
        }
        List<String> topics = new ArrayList<>();
        for (String line : joinWrappedLines(unitLines)) {
            String topic = line.replaceFirst("^[-*•\\d.)\\s]+", "").trim();
            if (topic.isBlank() || topic.length() > MAX_TOPIC_LENGTH) {
                continue;
            }
            if (topic.length() > 80 && !isLabeledBlock(topic)) {
                continue;
            }
            topics.add(topic);
            if (topics.size() >= MAX_TOPICS) {
                break;
            }
        }
        return List.copyOf(topics);
    }

    private static List<String> joinWrappedLines(List<String> lines) {
        List<String> joined = new ArrayList<>();
        for (String line : lines) {
            if (!joined.isEmpty() && isContinuation(joined.get(joined.size() - 1), line)) {
                int last = joined.size() - 1;
                joined.set(last, merge(joined.get(last), line));
            } else {
                joined.add(line);
            }
        }
        return joined;
    }

    private static boolean isContinuation(String previous, String next) {
        if (isLabeledBlock(next) || LIST_ITEM.matcher(next).find()) {
            return false;
        }
        if (previous.endsWith("-") || previous.endsWith(",")) {
            return true;
        }
        return previous.length() >= WRAP_LINE_LENGTH && !endsSentence(previous);
    }

    private static String merge(String previous, String next) {
        if (previous.endsWith("-")) {
            String stem = previous.substring(0, previous.length() - 1);
            if (!next.isEmpty() && Character.isLowerCase(next.charAt(0))) {
                return stem + next;
            }
            return previous + next;
        }
        return previous + " " + next;
    }

    private static boolean endsSentence(String line) {
        char last = line.charAt(line.length() - 1);
        return last == '.' || last == '?' || last == '!';
    }

    private static boolean isSectionHeading(String line, boolean numberedHeadings) {
        return SyllabusUnitExtractor.isLabeledHeading(line)
                || (numberedHeadings && SyllabusUnitExtractor.isNumberedHeading(line));
    }

    private static boolean isLabeledBlock(String line) {
        return LABELED_BLOCK.matcher(line).matches();
    }

    private static boolean isPageFooter(String line) {
        return PAGE_FOOTER.matcher(line).matches();
    }

    private static boolean isEndSection(String line) {
        return END_SECTION.matcher(line).matches();
    }
}
