package com.smartteach.assignment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A file the student attached to an essay answer. The bytes are in the bucket under
 * {@code objectKey}; {@code uploaded} turns true once the server has checked them.
 */
@Entity
@Table(name = "attempt_files")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AttemptFile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Set to NULL by the database when the attempt is deleted (see the cleanup in AttemptFileService). */
    @Column(name = "attempt_id", updatable = false)
    private Long attemptId;

    @Column(nullable = false, updatable = false)
    private int position;

    @Column(name = "object_key", nullable = false, updatable = false, length = 200)
    private String objectKey;

    @Column(name = "file_name", nullable = false, updatable = false, length = 200)
    private String fileName;

    @Column(name = "content_type", nullable = false, updatable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private boolean uploaded;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public AttemptFile(Long attemptId, int position, String objectKey, String fileName, String contentType,
            long sizeBytes, Instant now) {
        this.attemptId = attemptId;
        this.position = position;
        this.objectKey = objectKey;
        this.fileName = fileName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.createdAt = now;
    }
}
