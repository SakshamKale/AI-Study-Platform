package com.saksham.Aistudyplatform.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.dto.MoodleImportedFileResponse;
import com.saksham.Aistudyplatform.dto.SyllabusExtractionResponse;
import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.moodle.MoodleClient;
import com.saksham.Aistudyplatform.moodle.MoodleFileSummary;
import com.saksham.Aistudyplatform.moodle.MoodleModuleSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSectionSummary;
import com.saksham.Aistudyplatform.moodle.StudyMaterialClassifier;
import com.saksham.Aistudyplatform.moodle.SyllabusUnitExtractor;

@Service
public class MoodleFileImportService {

    static final int MAX_FILES = 40;

    private final MoodleClient moodleClient;
    private final SyllabusExtractionService syllabusExtractionService;
    private final OfficeTextExtractor officeTextExtractor;
    private final MoodleFileStore moodleFileStore;
    private final long maxFileSizeBytes;

    public MoodleFileImportService(
            MoodleClient moodleClient,
            SyllabusExtractionService syllabusExtractionService,
            OfficeTextExtractor officeTextExtractor,
            MoodleFileStore moodleFileStore,
            @Value("${syllabus.upload.max-file-size-bytes:10485760}") long maxFileSizeBytes) {
        this.moodleClient = moodleClient;
        this.syllabusExtractionService = syllabusExtractionService;
        this.officeTextExtractor = officeTextExtractor;
        this.moodleFileStore = moodleFileStore;
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    public MoodleFileImportResult importFiles(
            String siteUrl,
            String token,
            String siteHost,
            long moodleCourseId,
            String courseLabel,
            List<MoodleSectionSummary> sections,
            boolean downloadFiles) {
        List<MoodleImportedFileResponse> imported = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        String syllabusText = "";
        if (!downloadFiles) {
            skipped.add(courseLabel + ": file downloads are not enabled for this Moodle token.");
            return new MoodleFileImportResult(List.of(), "", List.copyOf(skipped));
        }

        int importedCount = 0;
        Set<String> importedNames = new LinkedHashSet<>();
        for (MoodleSectionSummary section : sections) {
            for (MoodleModuleSummary module : section.modules()) {
                boolean syllabusModule = isSyllabus(section.name(), module.name());
                if (!syllabusModule && !noteModule(module.moduleType())) {
                    continue;
                }
                for (MoodleFileSummary file : module.files()) {
                    if (importedCount >= MAX_FILES) {
                        skipped.add(courseLabel + ": file limit reached. Remaining files were not imported.");
                        return new MoodleFileImportResult(List.copyOf(imported), syllabusText, List.copyOf(skipped));
                    }
                    String fileName = safeFileName(file.fileName());
                    String extension = extension(fileName);
                    if (!supported(extension) && isPdfMime(file.mimeType())) {
                        extension = "pdf";
                        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                            fileName = fileName + ".pdf";
                        }
                    }
                    boolean syllabusHtml = syllabusModule && htmlFile(fileName, file.mimeType());
                    if (!supported(extension) && !syllabusHtml) {
                        continue;
                    }
                    if (importedNames.contains(fileName.toLowerCase(Locale.ROOT))) {
                        continue;
                    }
                    if (file.fileSize() > maxFileSizeBytes) {
                        skipped.add(courseLabel + ": " + fileName + " is larger than the file size limit.");
                        continue;
                    }
                    try {
                        byte[] bytes = moodleClient.downloadFile(siteUrl, token, file.fileUrl());
                        if (bytes.length > maxFileSizeBytes) {
                            skipped.add(courseLabel + ": " + fileName + " is larger than the file size limit.");
                            continue;
                        }
                        List<SyllabusPageResponse> pages = syllabusHtml
                                ? htmlPages(bytes)
                                : extract(fileName, extension, bytes);
                        String role = syllabusModule || syllabusRole(module.name(), fileName) ? "SYLLABUS" : "REFERENCE";
                        if ("REFERENCE".equals(role)
                                && StudyMaterialClassifier.isNonStudyMaterial(fileName, joinPages(pages))) {
                            continue;
                        }
                        imported.add(moodleFileStore.saveExtractedFile(
                                siteHost,
                                moodleCourseId,
                                module.id(),
                                fileName,
                                syllabusHtml ? "text/html" : contentType(extension),
                                bytes.length,
                                role,
                                pages));
                        importedNames.add(fileName.toLowerCase(Locale.ROOT));
                        importedCount++;
                        if ("SYLLABUS".equals(role) && syllabusText.isBlank()) {
                            syllabusText = joinPages(pages);
                        }
                    } catch (RuntimeException ignored) {
                        continue;
                    }
                }
            }
        }
        return new MoodleFileImportResult(List.copyOf(imported), syllabusText, List.copyOf(skipped));
    }

    public List<MoodleImportedFileResponse> listFiles(String siteHost, long moodleCourseId) {
        return moodleFileStore.listFiles(siteHost, moodleCourseId);
    }

    private List<SyllabusPageResponse> extract(String fileName, String extension, byte[] bytes) {
        if ("pdf".equals(extension)) {
            SyllabusExtractionResponse extraction = syllabusExtractionService.extract(
                    new ByteArrayMultipartFile(fileName, "application/pdf", bytes));
            return extraction.getPages();
        }
        return officeTextExtractor.extract(fileName, bytes);
    }

    private List<SyllabusPageResponse> htmlPages(byte[] bytes) {
        String text = SyllabusUnitExtractor.plainText(new String(bytes, StandardCharsets.UTF_8));
        return List.of(new SyllabusPageResponse(1, text));
    }

    private boolean syllabusRole(String moduleName, String fileName) {
        return containsSyllabus(moduleName) || containsSyllabus(fileName);
    }

    private boolean isSyllabus(String sectionName, String moduleName) {
        return containsSyllabus(sectionName) || containsSyllabus(moduleName);
    }

    private boolean containsSyllabus(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains("syllabus");
    }

    private boolean noteModule(String moduleType) {
        if (moduleType == null || moduleType.isBlank()) {
            return true;
        }
        String type = moduleType.toLowerCase(Locale.ROOT);
        return "resource".equals(type)
                || "folder".equals(type)
                || "book".equals(type)
                || "imscp".equals(type);
    }

    private boolean htmlFile(String fileName, String mimeType) {
        String extension = extension(fileName);
        return "html".equals(extension)
                || "htm".equals(extension)
                || (mimeType != null && mimeType.toLowerCase(Locale.ROOT).contains("html"));
    }

    private boolean isPdfMime(String mimeType) {
        return mimeType != null && mimeType.toLowerCase(Locale.ROOT).contains("pdf");
    }

    private boolean supported(String extension) {
        return "pdf".equals(extension)
                || "docx".equals(extension)
                || "pptx".equals(extension)
                || "xlsx".equals(extension);
    }

    private String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String contentType(String extension) {
        return switch (extension) {
            case "pdf" -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            default -> "application/octet-stream";
        };
    }

    private String safeFileName(String fileName) {
        String normalized = fileName == null ? "" : fileName.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        String safe = slash >= 0 ? normalized.substring(slash + 1) : normalized;
        if (safe.isBlank()) {
            return "unnamed";
        }
        return safe.length() <= 255 ? safe : safe.substring(0, 255);
    }

    private String joinPages(List<SyllabusPageResponse> pages) {
        StringBuilder text = new StringBuilder();
        for (SyllabusPageResponse page : pages) {
            if (page.getText() != null && !page.getText().isBlank()) {
                if (!text.isEmpty()) {
                    text.append('\n');
                }
                text.append(page.getText());
            }
        }
        return text.toString();
    }

    public record MoodleFileImportResult(
            List<MoodleImportedFileResponse> files,
            String syllabusText,
            List<String> skipped) {
    }
}
