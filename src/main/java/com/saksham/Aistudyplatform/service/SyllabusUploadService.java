package com.saksham.Aistudyplatform.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusUploadResponse;
import com.saksham.Aistudyplatform.exception.InvalidSyllabusFileException;

@Service
public class SyllabusUploadService {

    private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final int MAX_FILE_NAME_CHARACTERS = 255;

    private final long maxFileSizeBytes;

    public SyllabusUploadService(
            @Value("${syllabus.upload.max-file-size-bytes:10485760}") long maxFileSizeBytes) {
        if (maxFileSizeBytes <= 0) {
            throw new IllegalArgumentException("Syllabus upload size must be positive");
        }
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    public SyllabusUploadResponse validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidSyllabusFileException("A non-empty PDF file is required");
        }

        if (file.getSize() > maxFileSizeBytes) {
            throw new InvalidSyllabusFileException(
                    "The PDF file is too large. Maximum allowed size is " + maxFileSizeBytes + " bytes");
        }

        validatePdfSignature(file);

        return new SyllabusUploadResponse(
                safeFileName(file.getOriginalFilename()),
                PDF_CONTENT_TYPE,
                file.getSize(),
                true);
    }

    private void validatePdfSignature(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            byte[] signature = inputStream.readNBytes(PDF_SIGNATURE.length);
            if (!Arrays.equals(signature, PDF_SIGNATURE)) {
                throw new InvalidSyllabusFileException("The uploaded file is not a valid PDF");
            }
        } catch (IOException ex) {
            throw new InvalidSyllabusFileException("The uploaded PDF could not be read", ex);
        }
    }

    private String safeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            return "unnamed.pdf";
        }

        String normalized = originalFileName.replace('\\', '/');
        int lastSlash = normalized.lastIndexOf('/');
        String safeFileName = normalized.substring(lastSlash + 1);
        if (safeFileName.codePointCount(0, safeFileName.length()) > MAX_FILE_NAME_CHARACTERS) {
            throw new InvalidSyllabusFileException(
                    "The PDF filename must be " + MAX_FILE_NAME_CHARACTERS + " characters or fewer");
        }
        return safeFileName;
    }
}
