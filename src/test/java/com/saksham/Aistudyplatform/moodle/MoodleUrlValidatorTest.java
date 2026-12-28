package com.saksham.Aistudyplatform.moodle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetAddress;
import java.net.UnknownHostException;

import org.junit.jupiter.api.Test;

import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;

class MoodleUrlValidatorTest {

    private final MoodleUrlValidator validator = new MoodleUrlValidator(host -> {
        if ("moodle.example.edu".equals(host)) {
            return new InetAddress[] {InetAddress.getByName("8.8.8.8")};
        }
        if ("private.example.edu".equals(host)) {
            return new InetAddress[] {InetAddress.getByName("10.0.0.8")};
        }
        if (host.chars().allMatch(ch -> Character.isDigit(ch) || ch == '.' || ch == ':')) {
            return InetAddress.getAllByName(host);
        }
        throw new UnknownHostException(host);
    });

    @Test
    void acceptsPublicHttpsUrlAndRemovesTrailingSlash() {
        assertEquals(
                "https://moodle.example.edu/campus",
                validator.validateAndNormalize("https://moodle.example.edu/campus/"));
    }

    @Test
    void rejectsHttpLocalAndPrivateAddresses() {
        assertThrows(InvalidMoodleConnectionException.class,
                () -> validator.validateAndNormalize("http://moodle.example.edu"));
        assertThrows(InvalidMoodleConnectionException.class,
                () -> validator.validateAndNormalize("https://localhost/moodle"));
        assertThrows(InvalidMoodleConnectionException.class,
                () -> validator.validateAndNormalize("https://127.0.0.1"));
        assertThrows(InvalidMoodleConnectionException.class,
                () -> validator.validateAndNormalize("https://192.168.1.20"));
        assertThrows(InvalidMoodleConnectionException.class,
                () -> validator.validateAndNormalize("https://169.254.169.254"));
        assertThrows(InvalidMoodleConnectionException.class,
                () -> validator.validateAndNormalize("https://private.example.edu"));
    }

    @Test
    void rejectsTokenInTheUrl() {
        assertThrows(InvalidMoodleConnectionException.class,
                () -> validator.validateAndNormalize("https://moodle.example.edu?wstoken=secret"));
    }

    @Test
    void stripsTheTokenFromAMoodleFileUrl() {
        assertEquals(
                "https://moodle.example.edu/webservice/pluginfile.php/9/mod_resource/content/1/syllabus.pdf",
                validator.validateDownloadUrl(
                        "https://moodle.example.edu",
                        "https://moodle.example.edu/webservice/pluginfile.php/9/mod_resource/content/1/syllabus.pdf?token=secret"));
    }

    @Test
    void keepsEncodedSpacesInAMoodleFileName() {
        assertEquals(
                "https://moodle.example.edu/webservice/pluginfile.php/9/mod_resource/content/1/Java%20Practical%20Notes.pdf",
                validator.validateDownloadUrl(
                        "https://moodle.example.edu",
                        "https://moodle.example.edu/webservice/pluginfile.php/9/mod_resource/content/1/Java%20Practical%20Notes.pdf?token=secret"));
    }

    @Test
    void encodesLiteralSpacesInAMoodleFileName() {
        assertEquals(
                "https://moodle.example.edu/webservice/pluginfile.php/9/mod_resource/content/1/Java%20Practical%20Notes.pdf",
                validator.validateDownloadUrl(
                        "https://moodle.example.edu",
                        "https://moodle.example.edu/webservice/pluginfile.php/9/mod_resource/content/1/Java Practical Notes.pdf?token=secret"));
    }

    @Test
    void rejectsAFileUrlOnAnotherHost() {
        assertThrows(InvalidMoodleConnectionException.class, () -> validator.validateDownloadUrl(
                "https://moodle.example.edu",
                "https://files.example.edu/webservice/pluginfile.php/9/mod_resource/content/1/notes.pdf"));
    }
}
