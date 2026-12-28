package com.saksham.Aistudyplatform.ai;

import java.util.List;

import com.saksham.Aistudyplatform.dto.GeneratedNotePayload;

public interface NoteGenerator {

    GeneratedNotePayload generate(String subject, String topic);

    default GeneratedNotePayload generate(String subject, String topic, List<String> syllabusTopics) {
        return generate(subject, topic);
    }

    default GeneratedNotePayload generate(
            String subject,
            String topic,
            List<String> syllabusTopics,
            String studyContent) {
        return generate(subject, topic, syllabusTopics);
    }
}
