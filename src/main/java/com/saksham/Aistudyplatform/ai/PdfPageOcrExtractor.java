package com.saksham.Aistudyplatform.ai;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;

/**
 * Extracts readable text from specific scanned or image-only PDF pages.
 */
public interface PdfPageOcrExtractor {

    List<SyllabusPageResponse> extractText(MultipartFile file, List<Integer> pageNumbers);
}
