package com.saksham.Aistudyplatform.dto;

import java.util.List;

public record QuizQuestionResponse(Long id, int position, String prompt, List<String> options) { }
