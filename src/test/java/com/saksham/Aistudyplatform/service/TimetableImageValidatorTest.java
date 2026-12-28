package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.saksham.Aistudyplatform.exception.InvalidStudyPlanException;
import com.saksham.Aistudyplatform.exception.UnreadableTimetableImageException;

class TimetableImageValidatorTest {

    private final TimetableImageValidator validator = new TimetableImageValidator();

    @Test
    void acceptsAReadablePng() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "timetable.png", "image/png", pngBytes());

        TimetableImageValidator.ValidatedTimetableImage image = validator.validate(file);

        assertEquals("image/png", image.mimeType());
    }

    @Test
    void rejectsANonImageFile() {
        MockMultipartFile file = new MockMultipartFile("file", "notes.txt", "text/plain", "not an image".getBytes());

        assertThrows(InvalidStudyPlanException.class, () -> validator.validate(file));
    }

    @Test
    void rejectsAnUnreadablePngSignature() {
        byte[] broken = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
        MockMultipartFile file = new MockMultipartFile("file", "timetable.png", "image/png", broken);

        assertThrows(UnreadableTimetableImageException.class, () -> validator.validate(file));
    }

    private byte[] pngBytes() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
