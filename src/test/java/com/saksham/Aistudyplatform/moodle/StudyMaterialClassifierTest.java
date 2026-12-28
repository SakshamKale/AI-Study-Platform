package com.saksham.Aistudyplatform.moodle;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StudyMaterialClassifierTest {

    @Test
    void keepsSyllabusNotesAndPracticalFiles() {
        assertTrue(StudyMaterialClassifier.isStudyMaterial("CG-Syllabus-2026-27.pdf", "UNIT 1 REAL WORLD INTERACTION"));
        assertTrue(StudyMaterialClassifier.isStudyMaterial("Unit 1.pdf", "OpenGL rendering pipeline"));
        assertTrue(StudyMaterialClassifier.isStudyMaterial(
                "Practical 11-File_Handling_in_Java.pdf", "File handling practical"));
        assertTrue(StudyMaterialClassifier.isStudyMaterial("unit-notes.pdf", "Lecture notes"));
    }

    @Test
    void excludesDefaulterDetentionMarksAndNameLists() {
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial(
                "SYIT_Defaulter_Computer_Graphics_DivA.pdf", "Computer Graphics"));
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial(
                "Defaulter List upto 30-9-2026 (1).xlsx", ""));
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial(
                "Provisional Detention List-C1 batch.pdf", ""));
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial("CG_Div_A.pdf",
                "Computer Graphics Defaulter List Division A PRN No. Student Name"));
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial("DS_C.pdf",
                "Provisonal Detetion List Roll No PRN Name Batch % Attendance"));
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial("A1 and A2 CA_Marks.pdf",
                "MARKS FOR PRACTICAL INTERNAL ASSESSMENT"));
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial("IA__DC Total.pdf",
                "MARKS FOR THEORY INTERNAL ASSESSMENT"));
        assertTrue(StudyMaterialClassifier.isNonStudyMaterial("PL_A2 Batch.pdf",
                "Programming Lab Defaulter List A2 Batch PRN No. Student Name"));
        assertFalse(StudyMaterialClassifier.isLearnerUpload(null));
        assertTrue(StudyMaterialClassifier.isLearnerUpload(491L));
    }
}
