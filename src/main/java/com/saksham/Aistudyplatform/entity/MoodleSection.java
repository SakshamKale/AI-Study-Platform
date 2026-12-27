package com.saksham.Aistudyplatform.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "moodle_sections")
public class MoodleSection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private MoodleCourse course;

    @Column(name = "moodle_section_id", nullable = false)
    private long moodleSectionId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @OneToMany(mappedBy = "section", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MoodleModule> modules = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public MoodleCourse getCourse() {
        return course;
    }

    public void setCourse(MoodleCourse course) {
        this.course = course;
    }

    public long getMoodleSectionId() {
        return moodleSectionId;
    }

    public void setMoodleSectionId(long moodleSectionId) {
        this.moodleSectionId = moodleSectionId;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public List<MoodleModule> getModules() {
        return modules;
    }

    public void addModule(MoodleModule module) {
        module.setSection(this);
        modules.add(module);
    }
}
