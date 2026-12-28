package com.saksham.Aistudyplatform.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.InetAddress;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.saksham.Aistudyplatform.dto.MoodleConnectionCheckRequest;
import com.saksham.Aistudyplatform.dto.MoodleCourseImportResponse;
import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleUnitTopicResponse;
import com.saksham.Aistudyplatform.exception.InvalidMoodleConnectionException;
import com.saksham.Aistudyplatform.exception.MoodleUnavailableException;
import com.saksham.Aistudyplatform.moodle.MoodleClient;
import com.saksham.Aistudyplatform.moodle.MoodleCourseSummary;
import com.saksham.Aistudyplatform.moodle.MoodleModuleSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSectionSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSiteInfo;
import com.saksham.Aistudyplatform.moodle.MoodleUrlValidator;
import com.saksham.Aistudyplatform.moodle.SyllabusUnitExtractor.SyllabusUnit;

@ExtendWith(MockitoExtension.class)
class MoodleCourseImportServiceTest {

    @Mock
    private MoodleClient moodleClient;

    @Mock
    private MoodleCourseStore moodleCourseStore;

    @Mock
    private MoodleUnitTopicService moodleUnitTopicService;

    @Mock
    private MoodleFileImportService moodleFileImportService;

    private MoodleCourseImportService service;

    @BeforeEach
    void setUp() throws Exception {
        MoodleUrlValidator validator = new MoodleUrlValidator(
                host -> new InetAddress[] {InetAddress.getByName("8.8.8.8")});
        service = new MoodleCourseImportService(
                validator, moodleClient, moodleCourseStore, moodleUnitTopicService, moodleFileImportService);
        lenient().when(moodleFileImportService.importFiles(any(), any(), any(), eq(12L), any(), any(), eq(true)))
                .thenReturn(new MoodleFileImportService.MoodleFileImportResult(List.of(), "", List.of()));
        lenient().when(moodleFileImportService.listFiles(any(), eq(12L))).thenReturn(List.of());
    }

    @Test
    void mapsCourseToSubjectAndKeepsSectionsAsOrganization() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(new MoodleCourseSummary(12, "JAVA", "Java Programming", "Course summary")));
        when(moodleClient.getCourseContents("https://moodle.example.edu", "token-value", 12))
                .thenReturn(List.of(new MoodleSectionSummary(3, 1, "Week 1", "Intro", List.of())));
        when(moodleCourseStore.saveCourse(eq("https://moodle.example.edu"), any(), any()))
                .thenReturn(courseResponse());
        when(moodleUnitTopicService.listUnits("moodle.example.edu", 12)).thenReturn(List.of());

        MoodleCourseImportResponse response = service.importCourses(request());

        assertEquals(1, response.courses().size());
        assertEquals("Java Programming", response.courses().get(0).subjectName());
        assertEquals(List.of(), response.courses().get(0).unitTopics());
        assertEquals(
                List.of("Java Programming: No syllabus was found, so no syllabus topics were created."),
                response.skipped());
        verify(moodleCourseStore).saveCourse(eq("https://moodle.example.edu"), any(), any());
        verify(moodleUnitTopicService, never()).saveUnits(any(), eq(12L), any(), anyList());
    }

    @Test
    void createsUnitTopicsFromSyllabusTextAndDoesNotUseSectionsAsTopics() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(new MoodleCourseSummary(12, "JAVA", "Java Programming", "")));
        when(moodleClient.getCourseContents("https://moodle.example.edu", "token-value", 12))
                .thenReturn(List.of(
                        new MoodleSectionSummary(3, 1, "Week 1", "Intro", List.of()),
                        new MoodleSectionSummary(
                                4,
                                2,
                                "Resources",
                                "",
                                List.of(new MoodleModuleSummary(
                                        8,
                                        "Syllabus",
                                        "page",
                                        "Unit 1: Introduction\nUnit 2: Collections",
                                        "")))));
        when(moodleCourseStore.saveCourse(eq("https://moodle.example.edu"), any(), any()))
                .thenReturn(courseResponse());
        when(moodleUnitTopicService.saveUnits(eq("moodle.example.edu"), eq(12L), eq("Java Programming"), anyList()))
                .thenReturn(List.of("Introduction", "Collections"));
        when(moodleUnitTopicService.listUnits("moodle.example.edu", 12)).thenReturn(List.of(
                new MoodleUnitTopicResponse(21L, "Introduction"),
                new MoodleUnitTopicResponse(22L, "Collections")));

        MoodleCourseImportResponse response = service.importCourses(request());

        assertEquals(
                List.of(new MoodleUnitTopicResponse(21L, "Introduction"), new MoodleUnitTopicResponse(22L, "Collections")),
                response.courses().get(0).unitTopics());
        assertEquals(List.of(), response.skipped());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SyllabusUnit>> units = ArgumentCaptor.forClass(List.class);
        verify(moodleUnitTopicService).saveUnits(
                eq("moodle.example.edu"), eq(12L), eq("Java Programming"), units.capture());
        assertEquals(List.of("Introduction", "Collections"),
                units.getValue().stream().map(SyllabusUnit::name).toList());
    }

    @Test
    void createsUnitTopicsFromSyllabusPageTextWhenTheCourseHasNoTeacherNotes() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(new MoodleCourseSummary(12, "JAVA-PR", "Java Practical", "")));
        when(moodleClient.getCourseContents("https://moodle.example.edu", "token-value", 12))
                .thenReturn(List.of(new MoodleSectionSummary(
                        4,
                        1,
                        "General",
                        "",
                        List.of(
                                new MoodleModuleSummary(8, "Course Syllabus", "page", "", ""),
                                new MoodleModuleSummary(9, "Submit practical URL", "url", "", "https://forms.example.edu/submit")))));
        when(moodleCourseStore.saveCourse(eq("https://moodle.example.edu"), any(), any()))
                .thenReturn(new MoodleCourseResponse(
                        1L, "moodle.example.edu", 12, "Java Practical", "JAVA-PR", "", List.of(), List.of(), List.of()));
        when(moodleFileImportService.importFiles(any(), any(), any(), eq(12L), any(), any(), eq(true)))
                .thenReturn(new MoodleFileImportService.MoodleFileImportResult(
                        List.of(),
                        "Unit 1: Introduction\nUnit 2: Collections",
                        List.of()));
        when(moodleUnitTopicService.saveUnits(eq("moodle.example.edu"), eq(12L), eq("Java Practical"), anyList()))
                .thenReturn(List.of("Introduction", "Collections"));
        when(moodleUnitTopicService.listUnits("moodle.example.edu", 12)).thenReturn(List.of(
                new MoodleUnitTopicResponse(21L, "Introduction"),
                new MoodleUnitTopicResponse(22L, "Collections")));

        MoodleCourseImportResponse response = service.importCourses(request());

        assertEquals(
                List.of(new MoodleUnitTopicResponse(21L, "Introduction"), new MoodleUnitTopicResponse(22L, "Collections")),
                response.courses().get(0).unitTopics());
        assertEquals(List.of(), response.skipped());
    }

    @Test
    void createsUnitTopicsFromExtractedSyllabusFileText() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(new MoodleCourseSummary(12, "JAVA", "Java Programming", "")));
        when(moodleClient.getCourseContents("https://moodle.example.edu", "token-value", 12))
                .thenReturn(List.of(new MoodleSectionSummary(
                        4,
                        1,
                        "Resources",
                        "",
                        List.of(new MoodleModuleSummary(8, "Syllabus.pdf", "resource", "", "")))));
        when(moodleCourseStore.saveCourse(eq("https://moodle.example.edu"), any(), any()))
                .thenReturn(courseResponse());
        when(moodleFileImportService.importFiles(any(), any(), any(), eq(12L), any(), any(), eq(true)))
                .thenReturn(new MoodleFileImportService.MoodleFileImportResult(
                        List.of(),
                        "Unit 1: Introduction\nUnit 2: Collections",
                        List.of()));
        when(moodleUnitTopicService.saveUnits(eq("moodle.example.edu"), eq(12L), eq("Java Programming"), anyList()))
                .thenReturn(List.of("Introduction", "Collections"));
        when(moodleUnitTopicService.listUnits("moodle.example.edu", 12)).thenReturn(List.of(
                new MoodleUnitTopicResponse(21L, "Introduction"),
                new MoodleUnitTopicResponse(22L, "Collections")));

        MoodleCourseImportResponse response = service.importCourses(request());

        assertEquals(
                List.of(new MoodleUnitTopicResponse(21L, "Introduction"), new MoodleUnitTopicResponse(22L, "Collections")),
                response.courses().get(0).unitTopics());
        assertEquals(List.of(), response.skipped());
    }

    @Test
    void prefersSyllabusFileTextWhenItListsMorePracticalsThanMoodleText() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(new MoodleCourseSummary(12, "JAVA", "Java Programming", "")));
        when(moodleClient.getCourseContents("https://moodle.example.edu", "token-value", 12))
                .thenReturn(List.of(new MoodleSectionSummary(
                        4,
                        1,
                        "Resources",
                        "",
                        List.of(new MoodleModuleSummary(
                                8,
                                "Syllabus",
                                "page",
                                "Practical No. 5: Static keywords",
                                "")))));
        when(moodleCourseStore.saveCourse(eq("https://moodle.example.edu"), any(), any()))
                .thenReturn(courseResponse());
        when(moodleFileImportService.importFiles(any(), any(), any(), eq(12L), any(), any(), eq(true)))
                .thenReturn(new MoodleFileImportService.MoodleFileImportResult(
                        List.of(),
                        "PRACTICAL NO.05 STATIC KEYWORDS 2 HOURS PRACTICAL NO.06 POLYMORPHISM 2 HOURS PRACTICAL NO.07 INTERFACES 2 HOURS",
                        List.of()));
        when(moodleUnitTopicService.saveUnits(eq("moodle.example.edu"), eq(12L), eq("Java Programming"), anyList()))
                .thenReturn(List.of("STATIC KEYWORDS", "POLYMORPHISM", "INTERFACES"));
        when(moodleUnitTopicService.listUnits("moodle.example.edu", 12)).thenReturn(List.of(
                new MoodleUnitTopicResponse(21L, "STATIC KEYWORDS"),
                new MoodleUnitTopicResponse(22L, "POLYMORPHISM"),
                new MoodleUnitTopicResponse(23L, "INTERFACES")));

        service.importCourses(request());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SyllabusUnit>> units = ArgumentCaptor.forClass(List.class);
        verify(moodleUnitTopicService).saveUnits(
                eq("moodle.example.edu"), eq(12L), eq("Java Programming"), units.capture());
        assertEquals(
                List.of("practical:05", "practical:06", "practical:07"),
                units.getValue().stream().map(SyllabusUnit::key).toList());
    }

    @Test
    void skipsCourseContentsFailureAndContinues() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(new MoodleCourseSummary(12, "JAVA", "Java Programming", "")));
        when(moodleClient.getCourseContents("https://moodle.example.edu", "token-value", 12))
                .thenThrow(new MoodleUnavailableException("Moodle could not be reached"));
        when(moodleCourseStore.saveCourse(eq("https://moodle.example.edu"), any(), eq(List.of())))
                .thenReturn(courseResponse());
        when(moodleUnitTopicService.listUnits("moodle.example.edu", 12)).thenReturn(List.of());

        MoodleCourseImportResponse response = service.importCourses(request());

        assertEquals(1, response.courses().size());
        assertEquals(List.of("Java Programming: course contents could not be read."), response.skipped());
        verify(moodleUnitTopicService, never()).saveUnits(any(), eq(12L), any(), anyList());
    }

    @Test
    void listsAvailableCoursesWithoutImportingThem() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(
                        new MoodleCourseSummary(12, "JAVA", "Java Programming", ""),
                        new MoodleCourseSummary(13, "DB", "Databases", "")));

        var listed = service.listAvailableCourses(request());

        assertEquals(2, listed.size());
        assertEquals(12, listed.get(0).moodleCourseId());
        assertEquals("Java Programming", listed.get(0).fullName());
        verify(moodleCourseStore, never()).saveCourse(any(), any(), any());
        verify(moodleClient, never()).getCourseContents(any(), any(), eq(12L));
    }

    @Test
    void importsOnlyTheChosenCourses() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(readySite());
        when(moodleClient.getUserCourses("https://moodle.example.edu", "token-value", 7))
                .thenReturn(List.of(
                        new MoodleCourseSummary(12, "JAVA", "Java Programming", ""),
                        new MoodleCourseSummary(13, "DB", "Databases", "")));
        when(moodleClient.getCourseContents("https://moodle.example.edu", "token-value", 12))
                .thenReturn(List.of(new MoodleSectionSummary(3, 1, "Week 1", "Intro", List.of())));
        when(moodleCourseStore.saveCourse(eq("https://moodle.example.edu"), any(), any()))
                .thenReturn(courseResponse());
        when(moodleUnitTopicService.listUnits("moodle.example.edu", 12)).thenReturn(List.of());

        com.saksham.Aistudyplatform.dto.MoodleImportStartRequest request =
                new com.saksham.Aistudyplatform.dto.MoodleImportStartRequest();
        request.setSiteUrl("https://moodle.example.edu");
        request.setToken("token-value");
        request.setCourseIds(List.of(12L));

        MoodleCourseImportResponse response = service.importSelectedCourses(request, null);

        assertEquals(1, response.courses().size());
        verify(moodleClient).getCourseContents("https://moodle.example.edu", "token-value", 12);
        verify(moodleClient, never()).getCourseContents("https://moodle.example.edu", "token-value", 13);
    }

    @Test
    void rejectsImportWhenCourseReadFunctionsAreMissing() {
        when(moodleClient.getSiteInfo("https://moodle.example.edu", "token-value"))
                .thenReturn(new MoodleSiteInfo("Campus Moodle", 7, true, List.of()));

        assertThrows(InvalidMoodleConnectionException.class, () -> service.importCourses(request()));
        verify(moodleClient, never()).getUserCourses(any(), any(), eq(7L));
    }

    private MoodleCourseResponse courseResponse() {
        return new MoodleCourseResponse(
                1L, "moodle.example.edu", 12, "Java Programming", "JAVA", "Course summary", List.of(), List.of(), List.of());
    }

    private MoodleSiteInfo readySite() {
        return new MoodleSiteInfo(
                "Campus Moodle",
                7,
                true,
                List.of("core_enrol_get_users_courses", "core_course_get_contents"));
    }

    private MoodleConnectionCheckRequest request() {
        MoodleConnectionCheckRequest request = new MoodleConnectionCheckRequest();
        request.setSiteUrl("https://moodle.example.edu");
        request.setToken("token-value");
        return request;
    }
}
