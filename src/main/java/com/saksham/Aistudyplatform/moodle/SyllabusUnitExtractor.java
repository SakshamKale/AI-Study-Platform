package com.saksham.Aistudyplatform.moodle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SyllabusUnitExtractor {

    static final int MAX_UNITS = 40;

    private static final Pattern LABELED_HEADING = Pattern.compile(
            "(?i)^(?<label>units?|modules?|practicals?|pr\\.?|experiments?|exp\\.?|labs?|"
                    + "chapters?|topics?|lectures?|weeks?|assignments?)"
                    + "\\s*[-–.:)]?\\s*"
                    + "(?:no\\.?|number|num\\.?)?\\s*"
                    + "(?<num>[0-9]{1,3}|[ivxlcdm]{1,8})"
                    + "(?:\\s*(?:to|-|–|&)\\s*(?:[0-9]{1,3}|[ivxlcdm]{1,8}))?"
                    + "\\b"
                    + "(?:\\s*[:\\-–.)]\\s*(?<title>.+)|\\s+(?<plain>.+))?$");

    private static final Pattern NUMBERED_HEADING = Pattern.compile(
            "^(?<num>[0-9]{1,2})[.)]\\s+(?<title>.+)$");

    private SyllabusUnitExtractor() {
    }

    public static SyllabusUnitResult extract(List<MoodleSectionSummary> sections) {
        SyllabusText syllabus = findSyllabus(sections);
        if (syllabus == null) {
            return new SyllabusUnitResult(
                    List.of(),
                    "No syllabus was found, so no syllabus topics were created.");
        }

        List<SyllabusUnit> units = parseUnits(syllabus.text());
        if (units.isEmpty()) {
            return new SyllabusUnitResult(
                    List.of(),
                    "A syllabus named \"" + syllabus.name()
                            + "\" was found, but its topic list is not in the Moodle text.");
        }
        return new SyllabusUnitResult(units, "");
    }

    public static List<SyllabusUnit> extractFromText(String text) {
        return parseUnits(text);
    }

    public static String plainText(String html) {
        return stripHtml(html).replace('\u00a0', ' ').trim();
    }

    static boolean isLabeledHeading(String line) {
        return line != null && LABELED_HEADING.matcher(normalize(line)).matches();
    }

    static boolean isNumberedHeading(String line) {
        if (line == null) {
            return false;
        }
        Matcher matcher = NUMBERED_HEADING.matcher(normalize(line));
        return matcher.matches() && matcher.group("title").trim().length() >= 3;
    }

    static boolean usesNumberedHeadings(String text) {
        boolean numbered = false;
        for (String rawLine : stripHtml(text).split("\\R")) {
            String line = normalize(rawLine);
            if (line.isBlank()) {
                continue;
            }
            if (isLabeledHeading(line)) {
                return false;
            }
            if (isNumberedHeading(line)) {
                numbered = true;
            }
        }
        return numbered;
    }

    private static SyllabusText findSyllabus(List<MoodleSectionSummary> sections) {
        if (sections == null) {
            return null;
        }
        for (MoodleSectionSummary section : sections) {
            for (MoodleModuleSummary module : section.modules()) {
                if (containsSyllabus(module.name())) {
                    return new SyllabusText(
                            module.name().trim(),
                            join(module.description(), section.summary()));
                }
            }
        }
        for (MoodleSectionSummary section : sections) {
            if (containsSyllabus(section.name())) {
                StringBuilder text = new StringBuilder(nullToEmpty(section.summary()));
                for (MoodleModuleSummary module : section.modules()) {
                    text.append('\n').append(nullToEmpty(module.description()));
                }
                return new SyllabusText(section.name().trim(), text.toString());
            }
        }
        return null;
    }

    private static List<SyllabusUnit> parseUnits(String text) {
        List<String> lines = new ArrayList<>();
        boolean labeled = false;
        for (String rawLine : stripHtml(text).split("\\R")) {
            String line = normalize(rawLine);
            if (line.isBlank()) {
                continue;
            }
            lines.add(line);
            if (isLabeledHeading(line)) {
                labeled = true;
            }
        }

        Map<String, SyllabusUnit> units = new LinkedHashMap<>();
        for (String line : lines) {
            SyllabusUnit unit = labeled ? labeledUnit(line) : numberedUnit(line);
            if (unit == null) {
                continue;
            }
            units.putIfAbsent(unit.key(), unit);
            if (units.size() >= MAX_UNITS) {
                break;
            }
        }
        return new ArrayList<>(units.values());
    }

    private static SyllabusUnit labeledUnit(String line) {
        Matcher matcher = LABELED_HEADING.matcher(line);
        if (!matcher.matches()) {
            return null;
        }
        String title = firstNonBlank(matcher.group("title"), matcher.group("plain"));
        if (title == null) {
            title = line;
        }
        String key = keyPrefix(matcher.group("label")) + ":"
                + matcher.group("num").toLowerCase(Locale.ROOT);
        return new SyllabusUnit(key, limit(title));
    }

    private static SyllabusUnit numberedUnit(String line) {
        Matcher matcher = NUMBERED_HEADING.matcher(line);
        if (!matcher.matches()) {
            return null;
        }
        String title = matcher.group("title").trim();
        if (title.length() < 3) {
            return null;
        }
        return new SyllabusUnit("item:" + matcher.group("num"), limit(title));
    }

    private static String keyPrefix(String label) {
        String normalized = label.toLowerCase(Locale.ROOT).replace(".", "");
        if (normalized.startsWith("unit") || normalized.startsWith("module")) {
            return "unit";
        }
        if (normalized.startsWith("practical") || normalized.equals("pr")) {
            return "practical";
        }
        if (normalized.startsWith("experiment") || normalized.equals("exp")) {
            return "experiment";
        }
        if (normalized.startsWith("lab")) {
            return "lab";
        }
        if (normalized.startsWith("chapter")) {
            return "chapter";
        }
        if (normalized.startsWith("topic")) {
            return "topic";
        }
        if (normalized.startsWith("lecture")) {
            return "lecture";
        }
        if (normalized.startsWith("week")) {
            return "week";
        }
        return "assignment";
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (second != null && !second.isBlank()) {
            return second.trim();
        }
        return null;
    }

    private static String normalize(String line) {
        return line.trim().replaceAll("\\s+", " ");
    }

    private static String stripHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|li|h[1-6]|tr)>", "\n")
                .replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&");
    }

    private static boolean containsSyllabus(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).contains("syllabus");
    }

    private static String join(String first, String second) {
        return nullToEmpty(first) + "\n" + nullToEmpty(second);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String limit(String name) {
        return name.length() <= 255 ? name : name.substring(0, 255);
    }

    private record SyllabusText(String name, String text) {
    }

    public record SyllabusUnit(String key, String name) {
    }

    public record SyllabusUnitResult(List<SyllabusUnit> units, String notice) {
    }
}
