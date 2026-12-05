package com.smartteach.rag.entity;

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

/**
 * A document of the knowledge base: a page of the help guide (no owner) or a Pro teacher's upload.
 * Its chunks and their vectors are written and searched with plain SQL in {@code ChunkStore}, as JPA
 * has no type for pgvector's {@code vector}.
 */
@Entity
@Table(name = "kb_documents")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class KbDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", updatable = false)
    private Long ownerId;

    @Column(nullable = false, length = 200, updatable = false)
    private String title;

    @Column(name = "content_hash", nullable = false, length = 64, updatable = false)
    private String contentHash;

    @Column(name = "char_count", nullable = false, updatable = false)
    private int charCount;

    @Column(name = "chunk_count", nullable = false, updatable = false)
    private int chunkCount;

    @Column(name = "embedding_model", nullable = false, length = 50, updatable = false)
    private String embeddingModel;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public KbDocument(Long ownerId, String title, String contentHash, int charCount, int chunkCount,
                      String embeddingModel, Instant createdAt) {
        this.ownerId = ownerId;
        this.title = title;
        this.contentHash = contentHash;
        this.charCount = charCount;
        this.chunkCount = chunkCount;
        this.embeddingModel = embeddingModel;
        this.createdAt = createdAt;
    }
}
