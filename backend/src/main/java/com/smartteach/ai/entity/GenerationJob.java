package com.smartteach.ai.entity;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One request for AI question drafts: queued → running → done or failed. */
@Entity
@Table(name = "generation_jobs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GenerationJob {

    public static final String SOURCE_TEXT = "text";
    public static final String SOURCE_PDF = "pdf";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(nullable = false, length = 10)
    private GenerationStatus status;

    @Column(name = "source_kind", nullable = false, length = 4, updatable = false)
    private String sourceKind;

    @Column(name = "question_count", nullable = false, updatable = false)
    private int questionCount;

    @JdbcTypeCode(SqlTypes.JSON)
    private String questions;

    @JdbcTypeCode(SqlTypes.JSON)
    private String rejected;

    @Column(length = 300)
    private String error;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    public GenerationJob(Long ownerId, String sourceKind, int questionCount, Instant now) {
        this.ownerId = ownerId;
        this.sourceKind = sourceKind;
        this.questionCount = questionCount;
        this.status = GenerationStatus.QUEUED;
        this.createdAt = now;
    }

    public void start() {
        status = GenerationStatus.RUNNING;
    }

    public void finish(String questionsJson, String rejectedJson, Instant now) {
        status = GenerationStatus.DONE;
        questions = questionsJson;
        rejected = rejectedJson;
        finishedAt = now;
    }

    public void fail(String message, Instant now) {
        status = GenerationStatus.FAILED;
        error = message.length() > 300 ? message.substring(0, 300) : message;
        finishedAt = now;
    }
}
