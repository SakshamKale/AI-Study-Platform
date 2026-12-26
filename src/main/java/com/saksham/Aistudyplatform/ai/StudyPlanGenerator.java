package com.saksham.Aistudyplatform.ai;

import com.saksham.Aistudyplatform.dto.GeneratedStudyPlanPayload;
import com.saksham.Aistudyplatform.dto.StudyContextSnapshot;
import com.saksham.Aistudyplatform.dto.StudyPlanDraftRequest;

public interface StudyPlanGenerator {
    GeneratedStudyPlanPayload generate(StudyPlanDraftRequest request, StudyContextSnapshot context);

    default GeneratedStudyPlanPayload generateWithFeedback(
            StudyPlanDraftRequest request,
            StudyContextSnapshot context,
            GeneratedStudyPlanPayload previousAttempt,
            String validationError) {
        return generate(request, context);
    }
}
