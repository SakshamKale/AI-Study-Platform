package com.saksham.Aistudyplatform.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;

public interface PdfTextExtractor {

    List<SyllabusPageResponse> extract(MultipartFile file, int maxPages);
}
