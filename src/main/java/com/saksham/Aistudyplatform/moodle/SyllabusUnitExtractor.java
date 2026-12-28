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

    private static final Pattern UNIT_LINE = Pattern.compile(
            "(?i)^(?:unit|module)\\s+([0-9]{1,3}|[ivxlcdm]{1,8})\\b\\s*[:\\-–.)]?\\s+(.+)$");

    private SyllabusUnitExtractor() {
    }

    public static SyllabusUnitResult extract(List<MoodleSectionSummary> sections) {
        SyllabusText syllabus = findSyllabus(sections);
        if (syllabus == null) {
            return new SyllabusUnitResult(
                    List.of(),
                    "No syllabus was found, so no unit topics were created.");
        }

        List<SyllabusUnit> units = parseUnits(syllabus.text());
        if (units.isEmpty()) {
            return new SyllabusUnitResult(
                    List.of(),
                    "A syllabus named \"" + syllabus.name()
                            + "\" was found, but its unit list is not in the Moodle text.");
        }
        return new SyllabusUnitResult(units, "");
    }

    public static List<SyllabusUnit> extractFromText(String text) {
        return parseUnits(text);
    }

    public static String plainText(String html) {
        return stripHtml(html).replace('\u00a0', ' ').trim();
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
        Map<String, SyllabusUnit> units = new LinkedHashMap<>();
        for (String rawLine : stripHtml(text).split("\\R")) {
            String line = rawLine.trim().replaceAll("\\s+", " ");
            Matcher matcher = UNIT_LINE.matcher(line);
            if (!matcher.matches()) {
                continue;
            }
            String title = matcher.group(2).trim();
            if (title.isBlank()) {
                continue;
            }
            String key = "unit:" + matcher.group(1).toLowerCase(Locale.ROOT);
            units.putIfAbsent(key, new SyllabusUnit(key, limit(title)));
            if (units.size() >= MAX_UNITS) {
                break;
            }
        }
        return new ArrayList<>(units.values());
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
