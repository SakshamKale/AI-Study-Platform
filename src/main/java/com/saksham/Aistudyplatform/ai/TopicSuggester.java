package com.saksham.Aistudyplatform.ai;

import java.util.List;

import com.saksham.Aistudyplatform.dto.SyllabusPageResponse;
import com.saksham.Aistudyplatform.dto.SyllabusTopicSuggestion;

public interface TopicSuggester {

    List<SyllabusTopicSuggestion> suggest(String subject, List<SyllabusPageResponse> pages);
}
