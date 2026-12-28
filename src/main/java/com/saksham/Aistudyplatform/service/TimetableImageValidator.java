package com.saksham.Aistudyplatform.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.saksham.Aistudyplatform.exception.InvalidStudyPlanException;
import com.saksham.Aistudyplatform.exception.UnreadableTimetableImageException;

@Service
public class TimetableImageValidator {

    static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    static final long MAX_PIXELS = 12_000_000L;
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    public ValidatedTimetableImage validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidStudyPlanException("Upload one timetable image");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidStudyPlanException("The timetable image is larger than the 10 MB limit");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new UnreadableTimetableImageException("The timetable image could not be read");
        }
        String mimeType = mimeType(bytes);
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException exception) {
            throw new UnreadableTimetableImageException("The timetable image could not be read");
        }
        if (image == null) {
            throw new UnreadableTimetableImageException("The timetable image could not be read");
        }
        long pixels = (long) image.getWidth() * image.getHeight();
        if (pixels <= 0 || pixels > MAX_PIXELS) {
            throw new InvalidStudyPlanException("The timetable image is larger than the image size limit");
        }
        return new ValidatedTimetableImage(bytes, mimeType);
    }

    private String mimeType(byte[] bytes) {
        if (startsWith(bytes, JPEG)) {
            return "image/jpeg";
        }
        if (startsWith(bytes, PNG)) {
            return "image/png";
        }
        throw new InvalidStudyPlanException("Upload one JPEG or PNG timetable image");
    }

    private boolean startsWith(byte[] bytes, byte[] signature) {
        return bytes.length >= signature.length
                && Arrays.equals(Arrays.copyOf(bytes, signature.length), signature);
    }

    public record ValidatedTimetableImage(byte[] bytes, String mimeType) {
    }
}
