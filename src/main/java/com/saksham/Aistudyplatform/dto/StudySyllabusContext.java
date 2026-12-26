package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record StudySyllabusContext(Long documentId, String fileName, List<StudySyllabusPageContext> pages) {
}
