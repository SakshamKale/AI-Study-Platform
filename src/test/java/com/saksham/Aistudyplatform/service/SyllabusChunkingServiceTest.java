package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.saksham.Aistudyplatform.entity.SyllabusPage;

class SyllabusChunkingServiceTest {

    private final SyllabusChunkingService chunkingService = new SyllabusChunkingService();

    @Test
    void keepsShortPageTextInOneChunk() {
        var chunks = chunkingService.chunkPages(List.of(page(3, "Java classes")));

        assertEquals(1, chunks.size());
        assertEquals("Java classes", chunks.get(0).getText());
        assertEquals(3, chunks.get(0).getPageNumber());
        assertEquals(0, chunks.get(0).getChunkIndex());
    }

    @Test
    void splitsLongPageIntoBoundedChunksWithOverlap() {
        String text = "a".repeat(2000);
        var chunks = chunkingService.chunkPages(List.of(page(1, text)));

        assertEquals(3, chunks.size());
        assertEquals(1000, chunks.get(0).getText().length());
        assertEquals(1000, chunks.get(1).getText().length());
        assertEquals(300, chunks.get(2).getText().length());
        assertEquals(chunks.get(0).getText().substring(850), chunks.get(1).getText().substring(0, 150));
        assertEquals(chunks.get(0).getPageNumber(), chunks.get(1).getPageNumber());
        assertEquals(0, chunks.get(0).getChunkIndex());
        assertEquals(1, chunks.get(1).getChunkIndex());
    }

    @Test
    void keepsPagesSeparateAndSkipsBlankPages() {
        var chunks = chunkingService.chunkPages(List.of(
                page(1, "First page text"),
                page(2, "   \n  "),
                page(3, "Third page text")));

        assertEquals(2, chunks.size());
        assertEquals(1, chunks.get(0).getPageNumber());
        assertEquals(3, chunks.get(1).getPageNumber());
        assertTrue(chunks.stream().noneMatch(chunk -> chunk.getText().isBlank()));
    }

    private SyllabusPage page(int pageNumber, String text) {
        SyllabusPage page = new SyllabusPage();
        page.setPageNumber(pageNumber);
        page.setText(text);
        return page;
    }
}
