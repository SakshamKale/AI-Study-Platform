package com.saksham.Aistudyplatform.repository;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.saksham.Aistudyplatform.entity.SyllabusChunk;

public interface SyllabusChunkRepository extends JpaRepository<SyllabusChunk, Long> {

    List<SyllabusChunk> findByDocument_IdAndDocument_User_EmailOrderByPageNumberAscChunkIndexAsc(
            Long documentId,
            String email);

    List<SyllabusChunk> findByDocument_IdAndDocument_User_EmailAndEmbeddingIsNullOrderByPageNumberAscChunkIndexAsc(
            Long documentId,
            String email);

    @EntityGraph(attributePaths = "document")
    @Query("""
            select chunk
            from SyllabusChunk chunk
            where chunk.document.id = :documentId
              and chunk.document.user.email = :email
              and chunk.embedding is not null
            order by cosine_distance(chunk.embedding, :queryEmbedding)
            """)
    List<SyllabusChunk> findNearestForOwner(
            @Param("documentId") Long documentId,
            @Param("email") String email,
            @Param("queryEmbedding") float[] queryEmbedding,
            Pageable pageable);

    @EntityGraph(attributePaths = "document")
    @Query("""
            select chunk
            from SyllabusChunk chunk
            where chunk.document.user.email = :email
              and (chunk.document.sourceType is null or chunk.document.sourceType = 'UPLOAD')
              and chunk.embedding is not null
            order by cosine_distance(chunk.embedding, :queryEmbedding)
            """)
    List<SyllabusChunk> findNearestAcrossDocumentsForOwner(
            @Param("email") String email,
            @Param("queryEmbedding") float[] queryEmbedding,
            Pageable pageable);

    @EntityGraph(attributePaths = "document")
    @Query("""
            select chunk
            from SyllabusChunk chunk
            where chunk.document.user.email = :email
              and chunk.document.sourceType = 'MOODLE'
              and chunk.document.fileRole = 'REFERENCE'
              and chunk.document.moodleSiteHost = :siteHost
              and chunk.document.moodleCourseId = :moodleCourseId
              and (chunk.document.moodleTopicId is null or chunk.document.moodleTopicId = :topicId)
              and chunk.embedding is not null
              and (
                    chunk.document.moodleTopicId is not null
                    or (
                      lower(chunk.document.fileName) not like '%defaulter%'
                      and lower(chunk.document.fileName) not like '%detention%'
                      and lower(chunk.document.fileName) not like '%detetion%'
                      and lower(chunk.document.fileName) not like '%attendance%'
                      and lower(chunk.document.fileName) not like '%marks%'
                      and lower(chunk.document.fileName) not like '%marksheet%'
                      and lower(chunk.document.fileName) not like '%name list%'
                      and lower(chunk.document.fileName) not like '%student list%'
                    )
                  )
            order by cosine_distance(chunk.embedding, :queryEmbedding)
            """)
    List<SyllabusChunk> findNearestMoodleReferenceForOwner(
            @Param("email") String email,
            @Param("siteHost") String siteHost,
            @Param("moodleCourseId") Long moodleCourseId,
            @Param("topicId") Long topicId,
            @Param("queryEmbedding") float[] queryEmbedding,
            Pageable pageable);
}
