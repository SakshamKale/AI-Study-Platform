package com.saksham.Aistudyplatform.moodle;

import java.util.Locale;

public final class StudyMaterialClassifier {

    private StudyMaterialClassifier() {
    }

    public static boolean isStudyMaterial(String fileName, String text) {
        return !isNonStudyMaterial(fileName, text);
    }

    public static boolean isNonStudyMaterial(String fileName, String text) {
        String name = normalize(fileName);
        String body = normalize(text);
        return containsAny(name, NON_STUDY_NAME_MARKERS) || containsAny(body, NON_STUDY_TEXT_MARKERS)
                || looksLikeStudentList(body);
    }

    public static boolean isLearnerUpload(Long moodleTopicId) {
        return moodleTopicId != null;
    }

    private static final String[] NON_STUDY_NAME_MARKERS = {
            "defaulter",
            "detention",
            "detetion",
            "attendance",
            "marks",
            "marksheet",
            "mark sheet",
            "name list",
            "student list",
            "roll list",
            "ca evaluation",
            "ca marks"
    };

    private static final String[] NON_STUDY_TEXT_MARKERS = {
            "defaulter list",
            "detention list",
            "detetion list",
            "attendance for",
            "marks for",
            "internal assessment"
    };

    private static boolean looksLikeStudentList(String body) {
        if (body.isBlank()) {
            return false;
        }
        boolean named = body.contains("student name") || body.contains("name of student");
        boolean identified = body.contains("prn") || body.contains("roll no") || body.contains("roll number");
        return named && identified;
    }

    private static boolean containsAny(String value, String[] markers) {
        for (String marker : markers) {
            if (value.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT).replace('_', ' ').replace('-', ' ');
    }
}
