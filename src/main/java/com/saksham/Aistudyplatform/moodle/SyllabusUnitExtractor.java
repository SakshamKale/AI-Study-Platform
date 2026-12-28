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

    private static final String LABEL =
            "units?|modules?|practicals?|pr\\.?|experiments?|exp\\.?|labs?|"
                    + "chapters?|topics?|lectures?|weeks?|assignments?";

    private static final Pattern LABELED_HEADING = Pattern.compile(
            "(?i)^(?<label>" + LABEL + ")"
                    + "\\s*[-–.:)]?\\s*"
                    + "(?:no\\.?|number|num\\.?)?\\s*"
                    + "(?<num>[0-9]{1,3}|[ivxlcdm]{1,8})"
                    + "(?:\\s*[-–]?\\s*part\\s*(?<part>[a-z0-9]+))?"
                    + "(?:\\s*(?:to|-|–|&)\\s*(?:[0-9]{1,3}|[ivxlcdm]{1,8}))?"
                    + "\\b"
                    + "(?:\\s*[:\\-–.)]\\s*(?<title>.+)|\\s+(?<plain>.+))?$");

    private static final Pattern HEADING_BREAK = Pattern.compile(
            "(?i)(?<!\\A)(?=\\b(?:" + LABEL + ")"
                    + "\\s*[-–.:)]?\\s*"
                    + "(?:no\\.?|number|num\\.?)?\\s*"
                    + "(?:[0-9]{1,3}|[ivxlcdm]{1,8})\\b)");

    private static final Pattern NUMBERED_HEADING = Pattern.compile(
            "^(?<num>[0-9]{1,2})[.)]\\s+(?<title>.+)$");

    private static final Pattern TITLE_CUT = Pattern.compile(
            "(?i)\\s+(?:\\d+\\s*hours?\\b|[a-d]\\)\\s).*$");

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

    static List<String> headingLines(String text) {
        List<String> lines = new ArrayList<>();
        for (String rawLine : splitHeadings(stripHtml(text)).split("\\R")) {
            String line = normalize(rawLine);
            if (!line.isBlank()) {
                lines.add(line);
            }
        }
        return lines;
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
        for (String line : headingLines(text)) {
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
        List<String> lines = headingLines(text);
        boolean labeled = false;
        for (String line : lines) {
            if (isLabeledHeading(line)) {
                labeled = true;
                break;
            }
        }

        Map<String, SyllabusUnit> units = new LinkedHashMap<>();
        for (String line : lines) {
            SyllabusUnit unit = labeled ? labeledUnit(line) : numberedUnit(line);
            if (unit == null) {
                continue;
            }
            String key = uniqueKey(units, unit.key());
            units.put(key, new SyllabusUnit(key, unit.name()));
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
        String title = shortTitle(firstNonBlank(matcher.group("title"), matcher.group("plain")));
        if (title == null) {
            title = line;
        }
        String part = matcher.group("part");
        if (part != null && !title.toLowerCase(Locale.ROOT).contains("part " + part.toLowerCase(Locale.ROOT))) {
            title = title + " Part " + part.toUpperCase(Locale.ROOT);
        }
        String key = keyPrefix(matcher.group("label")) + ":"
                + matcher.group("num").toLowerCase(Locale.ROOT);
        if (part != null && !part.isBlank()) {
            key = key + ":part-" + part.toLowerCase(Locale.ROOT);
        }
        return new SyllabusUnit(key, limit(title));
    }

    private static SyllabusUnit numberedUnit(String line) {
        Matcher matcher = NUMBERED_HEADING.matcher(line);
        if (!matcher.matches()) {
            return null;
        }
        String title = shortTitle(matcher.group("title"));
        if (title == null || title.length() < 3) {
            return null;
        }
        return new SyllabusUnit("item:" + matcher.group("num"), limit(title));
    }

    private static String uniqueKey(Map<String, SyllabusUnit> units, String baseKey) {
        if (!units.containsKey(baseKey)) {
            return baseKey;
        }
        int suffix = 2;
        String candidate = baseKey + ":" + suffix;
        while (units.containsKey(candidate)) {
            suffix++;
            candidate = baseKey + ":" + suffix;
        }
        return candidate;
    }

    private static String shortTitle(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String shortened = TITLE_CUT.matcher(title.trim()).replaceFirst("").trim();
        return shortened.isBlank() ? title.trim() : shortened;
    }

    private static String splitHeadings(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        return HEADING_BREAK.matcher(text.replace('\u00a0', ' ')).replaceAll("\n");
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
