package com.saksham.Aistudyplatform.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.exception.SyllabusExtractionException;

@Service
public class OfficeTextExtractor {

    static final int MAX_ZIP_ENTRIES = 300;
    static final int MAX_UNCOMPRESSED_BYTES = 20_000_000;
    static final int MAX_TEXT_CHARACTERS = 200_000;

    public List<SyllabusPageResponse> extract(String fileName, byte[] bytes) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".docx")) {
            return List.of(new SyllabusPageResponse(1, limit(readDocx(bytes))));
        }
        if (lower.endsWith(".pptx")) {
            return readPagedXml(bytes, "ppt/slides/slide", ".xml");
        }
        if (lower.endsWith(".xlsx")) {
            return readSpreadsheet(bytes);
        }
        throw new SyllabusExtractionException("This Office file type is not supported");
    }

    private String readDocx(byte[] bytes) {
        String xml = readEntry(bytes, "word/document.xml");
        if (xml == null) {
            throw new SyllabusExtractionException("The Word file could not be read");
        }
        return xmlText(xml);
    }

    private List<SyllabusPageResponse> readPagedXml(byte[] bytes, String prefix, String suffix) {
        List<NamedXml> slides = readEntries(bytes, prefix, suffix);
        if (slides.isEmpty()) {
            throw new SyllabusExtractionException("The PowerPoint file could not be read");
        }
        slides.sort((left, right) -> Integer.compare(left.number(), right.number()));
        List<SyllabusPageResponse> pages = new ArrayList<>();
        int total = 0;
        for (NamedXml slide : slides) {
            String text = limit(xmlText(slide.xml()));
            total += text.length();
            if (total > MAX_TEXT_CHARACTERS) {
                throw new SyllabusExtractionException(
                        "The extracted Office text is too large. Maximum allowed is " + MAX_TEXT_CHARACTERS + " characters");
            }
            pages.add(new SyllabusPageResponse(pages.size() + 1, text));
        }
        return pages;
    }

    private List<SyllabusPageResponse> readSpreadsheet(byte[] bytes) {
        List<String> shared = sharedStrings(readEntry(bytes, "xl/sharedStrings.xml"));
        List<NamedXml> sheets = readEntries(bytes, "xl/worksheets/sheet", ".xml");
        if (sheets.isEmpty()) {
            throw new SyllabusExtractionException("The spreadsheet could not be read");
        }
        sheets.sort((left, right) -> Integer.compare(left.number(), right.number()));
        List<SyllabusPageResponse> pages = new ArrayList<>();
        int total = 0;
        for (NamedXml sheet : sheets) {
            String text = limit(sheetText(sheet.xml(), shared));
            total += text.length();
            if (total > MAX_TEXT_CHARACTERS) {
                throw new SyllabusExtractionException(
                        "The extracted Office text is too large. Maximum allowed is " + MAX_TEXT_CHARACTERS + " characters");
            }
            pages.add(new SyllabusPageResponse(pages.size() + 1, text));
        }
        return pages;
    }

    private List<String> sharedStrings(String xml) {
        if (xml == null) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        int index = 0;
        while (true) {
            int start = xml.indexOf("<si", index);
            if (start < 0) {
                break;
            }
            int end = xml.indexOf("</si>", start);
            if (end < 0) {
                break;
            }
            values.add(xmlText(xml.substring(start, end)));
            index = end + 5;
        }
        return values;
    }

    private String sheetText(String xml, List<String> shared) {
        StringBuilder text = new StringBuilder();
        int index = 0;
        while (true) {
            int cellStart = xml.indexOf("<c", index);
            if (cellStart < 0) {
                break;
            }
            int cellEnd = xml.indexOf("</c>", cellStart);
            if (cellEnd < 0) {
                break;
            }
            String cell = xml.substring(cellStart, cellEnd);
            String value = cellValue(cell, shared);
            if (!value.isBlank()) {
                if (!text.isEmpty()) {
                    text.append('\n');
                }
                text.append(value);
            }
            index = cellEnd + 4;
        }
        return text.toString();
    }

    private String cellValue(String cell, List<String> shared) {
        if (cell.contains("t=\"s\"") || cell.contains("t='s'")) {
            String raw = tagText(cell, "v");
            try {
                int sharedIndex = Integer.parseInt(raw.trim());
                if (sharedIndex >= 0 && sharedIndex < shared.size()) {
                    return shared.get(sharedIndex);
                }
            } catch (NumberFormatException ignored) {
                return "";
            }
            return "";
        }
        String inline = tagText(cell, "t");
        if (!inline.isBlank()) {
            return inline;
        }
        return tagText(cell, "v");
    }

    private String readEntry(byte[] bytes, String expectedName) {
        for (NamedXml entry : readEntries(bytes, expectedName, "")) {
            if (entry.name().equals(expectedName)) {
                return entry.xml();
            }
        }
        return null;
    }

    private List<NamedXml> readEntries(byte[] bytes, String prefix, String suffix) {
        List<NamedXml> entries = new ArrayList<>();
        int entryCount = 0;
        int uncompressed = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw new SyllabusExtractionException("The Office file has too many internal parts");
                }
                String name = entry.getName() == null ? "" : entry.getName().replace('\\', '/');
                if (name.contains("..")) {
                    throw new SyllabusExtractionException("The Office file contains an unsafe path");
                }
                byte[] content = zip.readAllBytes();
                uncompressed += content.length;
                if (uncompressed > MAX_UNCOMPRESSED_BYTES) {
                    throw new SyllabusExtractionException("The Office file expands beyond the allowed size");
                }
                boolean match = suffix.isEmpty()
                        ? name.equals(prefix)
                        : name.startsWith(prefix) && name.endsWith(suffix);
                if (match) {
                    entries.add(new NamedXml(name, trailingNumber(name, prefix, suffix), new String(content, StandardCharsets.UTF_8)));
                }
            }
        } catch (SyllabusExtractionException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new SyllabusExtractionException("The Office file could not be read", exception);
        }
        return entries;
    }

    private int trailingNumber(String name, String prefix, String suffix) {
        if (suffix.isEmpty() || !name.startsWith(prefix) || !name.endsWith(suffix)) {
            return 0;
        }
        String middle = name.substring(prefix.length(), name.length() - suffix.length());
        try {
            return Integer.parseInt(middle);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private String xmlText(String xml) {
        String withBreaks = xml
                .replaceAll("(?i)</w:p>", "\n")
                .replaceAll("(?i)</a:p>", "\n")
                .replaceAll("(?i)<w:tab[^/]*/>", " ")
                .replaceAll("(?i)<a:br[^/]*/>", "\n");
        String stripped = withBreaks.replaceAll("<[^>]+>", "");
        return decode(stripped).replace('\u00a0', ' ').trim();
    }

    private String tagText(String xml, String tag) {
        int start = xml.indexOf("<" + tag);
        if (start < 0) {
            return "";
        }
        int openEnd = xml.indexOf('>', start);
        int end = xml.indexOf("</" + tag + ">", openEnd);
        if (openEnd < 0 || end < 0) {
            return "";
        }
        return decode(xml.substring(openEnd + 1, end)).trim();
    }

    private String decode(String value) {
        return value
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'");
    }

    private String limit(String text) {
        if (text.length() <= MAX_TEXT_CHARACTERS) {
            return text;
        }
        throw new SyllabusExtractionException(
                "The extracted Office text is too large. Maximum allowed is " + MAX_TEXT_CHARACTERS + " characters");
    }

    private record NamedXml(String name, int number, String xml) {
    }
}
