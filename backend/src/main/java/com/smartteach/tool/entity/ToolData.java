package com.smartteach.tool.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** What a Pro user saved for one tool. The server stores the tool's JSON as is and never reads into it. */
@Entity
@Table(name = "tool_data")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ToolData {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "tool_slug", nullable = false, length = 40, updatable = false)
    private String toolSlug;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String data;

    @Version
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ToolData(Long userId, String toolSlug) {
        this.userId = userId;
        this.toolSlug = toolSlug;
    }

    public void replace(String data, Instant now) {
        this.data = data;
        this.updatedAt = now;
    }
}
