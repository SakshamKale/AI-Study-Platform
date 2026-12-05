package com.saksham.Aistudyplatform.ai;

import com.saksham.Aistudyplatform.dto.GeneratedNotePayload;

public interface NoteGenerator {

    GeneratedNotePayload generate(String subject, String topic);
}
