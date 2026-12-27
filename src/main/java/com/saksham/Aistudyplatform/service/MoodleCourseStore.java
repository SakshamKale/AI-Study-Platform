package com.saksham.Aistudyplatform.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saksham.Aistudyplatform.dto.MoodleCourseResponse;
import com.saksham.Aistudyplatform.dto.MoodleModuleResponse;
import com.saksham.Aistudyplatform.dto.MoodleSectionResponse;
import com.saksham.Aistudyplatform.entity.AppUser;
import com.saksham.Aistudyplatform.entity.MoodleCourse;
import com.saksham.Aistudyplatform.entity.MoodleModule;
import com.saksham.Aistudyplatform.entity.MoodleSection;
import com.saksham.Aistudyplatform.moodle.MoodleCourseSummary;
import com.saksham.Aistudyplatform.moodle.MoodleModuleSummary;
import com.saksham.Aistudyplatform.moodle.MoodleSectionSummary;
import com.saksham.Aistudyplatform.repository.AppUserRepository;
import com.saksham.Aistudyplatform.repository.MoodleCourseRepository;

@Service
public class MoodleCourseStore {

    private final MoodleCourseRepository moodleCourseRepository;
    private final AppUserRepository appUserRepository;

    public MoodleCourseStore(
            MoodleCourseRepository moodleCourseRepository,
            AppUserRepository appUserRepository) {
        this.moodleCourseRepository = moodleCourseRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public MoodleCourseResponse saveCourse(
            String siteUrl,
            MoodleCourseSummary courseSummary,
            List<MoodleSectionSummary> sections) {
        String email = currentEmail();
        String siteHost = URI.create(siteUrl).getHost();
        AppUser user = appUserRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));

        MoodleCourse course = moodleCourseRepository
                .findByUserEmailAndSiteHostAndMoodleCourseId(email, siteHost, courseSummary.id())
                .orElseGet(MoodleCourse::new);
        course.setUser(user);
        course.setSiteHost(siteHost);
        course.setSiteUrl(siteUrl);
        course.setMoodleCourseId(courseSummary.id());
        course.setShortName(limit(courseSummary.shortName(), 255, "course-" + courseSummary.id()));
        course.setSubjectName(subjectName(courseSummary));
        course.setSummary(limit(courseSummary.summary(), 4000, ""));
        course.replaceSections(toSections(sections));
        return toResponse(moodleCourseRepository.save(course));
    }

    @Transactional(readOnly = true)
    public List<MoodleCourseResponse> listOwnedCourses() {
        return moodleCourseRepository.findByUserEmailOrderBySubjectNameAsc(currentEmail()).stream()
                .map(this::toResponse)
                .toList();
    }

    private List<MoodleSection> toSections(List<MoodleSectionSummary> sections) {
        List<MoodleSection> saved = new ArrayList<>();
        for (MoodleSectionSummary sectionSummary : sections) {
            MoodleSection section = new MoodleSection();
            section.setMoodleSectionId(sectionSummary.id());
            section.setPosition(sectionSummary.position());
            section.setName(limit(sectionSummary.name(), 255, "Section " + sectionSummary.position()));
            section.setSummary(limit(sectionSummary.summary(), 4000, ""));
            for (MoodleModuleSummary moduleSummary : sectionSummary.modules()) {
                MoodleModule module = new MoodleModule();
                module.setMoodleModuleId(moduleSummary.id());
                module.setName(limit(moduleSummary.name(), 255, "Activity"));
                module.setModuleType(limit(moduleSummary.moduleType(), 100, "unknown"));
                module.setDescription(limit(moduleSummary.description(), 4000, ""));
                module.setResourceUrl(limit(stripQuery(moduleSummary.resourceUrl()), 1000, ""));
                section.addModule(module);
            }
            saved.add(section);
        }
        return saved;
    }

    private MoodleCourseResponse toResponse(MoodleCourse course) {
        List<MoodleSectionResponse> sections = course.getSections().stream()
                .map(section -> new MoodleSectionResponse(
                        section.getMoodleSectionId(),
                        section.getPosition(),
                        section.getName(),
                        section.getSummary(),
                        section.getModules().stream()
                                .map(module -> new MoodleModuleResponse(
                                        module.getMoodleModuleId(),
                                        module.getName(),
                                        module.getModuleType(),
                                        module.getDescription(),
                                        module.getResourceUrl()))
                                .toList()))
                .toList();
        return new MoodleCourseResponse(
                course.getId(),
                course.getSiteHost(),
                course.getMoodleCourseId(),
                course.getSubjectName(),
                course.getShortName(),
                course.getSummary(),
                sections,
                List.of(),
                List.of());
    }

    private String stripQuery(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        int query = url.indexOf('?');
        int fragment = url.indexOf('#');
        int cut = url.length();
        if (query >= 0) {
            cut = Math.min(cut, query);
        }
        if (fragment >= 0) {
            cut = Math.min(cut, fragment);
        }
        return url.substring(0, cut);
    }

    private String subjectName(MoodleCourseSummary courseSummary) {
        if (courseSummary.fullName() != null && !courseSummary.fullName().isBlank()) {
            return limit(courseSummary.fullName(), 255, "Moodle course " + courseSummary.id());
        }
        if (courseSummary.shortName() != null && !courseSummary.shortName().isBlank()) {
            return limit(courseSummary.shortName(), 255, "Moodle course " + courseSummary.id());
        }
        return "Moodle course " + courseSummary.id();
    }

    private String limit(String value, int max, String fallback) {
        String text = value == null || value.isBlank() ? fallback : value.trim();
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max);
    }

    private String currentEmail() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
