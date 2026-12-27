package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckResponse;
import com.saksham.Aistudyplatform.moodle.MoodleClient;
import com.saksham.Aistudyplatform.moodle.MoodleSiteInfo;
import com.saksham.Aistudyplatform.moodle.MoodleUrlValidator;

@ExtendWith(MockitoExtension.class)
class MoodleConnectionServiceTest {

    @Mock
    private MoodleClient moodleClient;

    private MoodleConnectionService service;

    @BeforeEach
    void setUp() throws Exception {
        MoodleUrlValidator validator = new MoodleUrlValidator(
                host -> new InetAddress[] {InetAddress.getByName("8.8.8.8")});
        service = new MoodleConnectionService(validator, moodleClient);
    }

    @Test
    void readyWhenRequiredFunctionsAndDownloadsAreAvailable() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(new MoodleSiteInfo(
                        "Campus Moodle",
                        7,
                        true,
                        List.of("core_enrol_get_users_courses", "core_course_get_contents")));

        MoodleConnectionCheckResponse response = service.check(request());

        assertTrue(response.ready());
        assertEquals("Campus Moodle", response.siteName());
        assertTrue(response.missingFunctions().isEmpty());
        verify(moodleClient).getSiteInfo("https://moodle.example.edu", "token-value");
    }

    @Test
    void reportsMissingFunctionsWithoutSavingTheToken() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(new MoodleSiteInfo("Campus Moodle", 7, true, List.of("core_enrol_get_users_courses")));

        MoodleConnectionCheckResponse response = service.check(request());

        assertFalse(response.ready());
        assertEquals(List.of("core_course_get_contents"), response.missingFunctions());
        assertTrue(response.message().contains("required read functions"));
    }

    private MoodleConnectionCheckRequest request() {
        MoodleConnectionCheckRequest request = new MoodleConnectionCheckRequest();
        request.setSiteUrl("https://moodle.example.edu/");
        request.setToken("token-value");
        return request;
    }
}
