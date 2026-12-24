package com.saksham.Aistudyplatform.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.saksham.Aistudyplatform.entity.SyllabusChunk;
import com.saksham.Aistudyplatform.entity.SyllabusPage;

@Service
public class SyllabusChunkingService {

    static final int CHUNK_MAX_CHARACTERS = 1000;
    static final int CHUNK_OVERLAP_CHARACTERS = 150;
    private static final int NEXT_CHUNK_STEP = CHUNK_MAX_CHARACTERS - CHUNK_OVERLAP_CHARACTERS;

    public List<SyllabusChunk> chunkPages(List<SyllabusPage> pages) {
        List<SyllabusChunk> chunks = new ArrayList<>();

        for (SyllabusPage page : pages) {
            String text = page.getText();
            if (text == null || text.isBlank()) {
                continue;
            }

            int chunkIndex = 0;
            for (int start = 0; start < text.length(); start += NEXT_CHUNK_STEP) {
                int end = Math.min(start + CHUNK_MAX_CHARACTERS, text.length());
                SyllabusChunk chunk = new SyllabusChunk();
                chunk.setPageNumber(page.getPageNumber());
                chunk.setChunkIndex(chunkIndex++);
                chunk.setText(text.substring(start, end));
                chunks.add(chunk);

                if (end == text.length()) {
                    break;
                }
            }
        }

        return chunks;
    }
}
