package com.saksham.Aistudyplatform.entity;

import java.time.Instant;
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
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "syllabus_documents")
public class SyllabusDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "page_count", nullable = false)
    private int pageCount;

    @Column(name = "character_count", nullable = false)
    private long characterCount;

    @Column(name = "source_type", length = 20, columnDefinition = "varchar(20) not null default 'UPLOAD'")
    private String sourceType = "UPLOAD";

    @Column(name = "file_role", length = 20)
    private String fileRole;

    @Column(name = "moodle_site_host", length = 255)
    private String moodleSiteHost;

    @Column(name = "moodle_course_id")
    private Long moodleCourseId;

    @Column(name = "moodle_module_id")
    private Long moodleModuleId;

    @Column(name = "moodle_topic_id")
    private Long moodleTopicId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("pageNumber ASC")
    private List<SyllabusPage> pages = new ArrayList<>();

    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("pageNumber ASC, chunkIndex ASC")
    private List<SyllabusChunk> chunks = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public AppUser getUser() {
        return user;
    }

    public void setUser(AppUser user) {
        this.user = user;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    public int getPageCount() {
        return pageCount;
    }

    public void setPageCount(int pageCount) {
        this.pageCount = pageCount;
    }

    public long getCharacterCount() {
        return characterCount;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public String getFileRole() {
        return fileRole;
    }

    public void setFileRole(String fileRole) {
        this.fileRole = fileRole;
    }

    public String getMoodleSiteHost() {
        return moodleSiteHost;
    }

    public void setMoodleSiteHost(String moodleSiteHost) {
        this.moodleSiteHost = moodleSiteHost;
    }

    public Long getMoodleCourseId() {
        return moodleCourseId;
    }

    public void setMoodleCourseId(Long moodleCourseId) {
        this.moodleCourseId = moodleCourseId;
    }

    public Long getMoodleModuleId() {
        return moodleModuleId;
    }

    public void setMoodleModuleId(Long moodleModuleId) {
        this.moodleModuleId = moodleModuleId;
    }

    public Long getMoodleTopicId() {
        return moodleTopicId;
    }

    public void setMoodleTopicId(Long moodleTopicId) {
        this.moodleTopicId = moodleTopicId;
    }

    public boolean isUploadedDocument() {
        return sourceType == null || sourceType.isBlank() || "UPLOAD".equals(sourceType);
    }

    public void replacePages(List<SyllabusPage> replacement) {
        pages.clear();
        for (SyllabusPage page : replacement) {
            addPage(page);
        }
    }

    public void replaceChunks(List<SyllabusChunk> replacement) {
        chunks.clear();
        for (SyllabusChunk chunk : replacement) {
            addChunk(chunk);
        }
    }

    public void setCharacterCount(long characterCount) {
        this.characterCount = characterCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<SyllabusPage> getPages() {
        return pages;
    }

    public void addPage(SyllabusPage page) {
        pages.add(page);
        page.setDocument(this);
    }

    public List<SyllabusChunk> getChunks() {
        return chunks;
    }

    public void addChunk(SyllabusChunk chunk) {
        chunks.add(chunk);
        chunk.setDocument(this);
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
