package com.saksham.Aistudyplatform.ai;

import java.util.List;

import com.saksham.Aistudyplatform.dto.GeneratedSyllabusAnswer;
import com.saksham.Aistudyplatform.entity.SyllabusChunk;

public interface SyllabusAnswerGenerator {

    GeneratedSyllabusAnswer answer(String question, List<SyllabusChunk> evidence);
}
