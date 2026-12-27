package com.saksham.Aistudyplatform.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "moodle_modules")
public class MoodleModule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false)
    private MoodleSection section;

    @Column(name = "moodle_module_id", nullable = false)
    private long moodleModuleId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "module_type", nullable = false, length = 100)
    private String moduleType;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "resource_url", length = 1000)
    private String resourceUrl;

    public Long getId() {
        return id;
    }

    public void setSection(MoodleSection section) {
        this.section = section;
    }

    public long getMoodleModuleId() {
        return moodleModuleId;
    }

    public void setMoodleModuleId(long moodleModuleId) {
        this.moodleModuleId = moodleModuleId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getModuleType() {
        return moduleType;
    }

    public void setModuleType(String moduleType) {
        this.moduleType = moduleType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getResourceUrl() {
        return resourceUrl;
    }

    public void setResourceUrl(String resourceUrl) {
        this.resourceUrl = resourceUrl;
    }
}
