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
import lombok.Setter;

@Entity
@Table(name = "tools")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tool {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 40)
    private String slug;

    @Column(nullable = false, updatable = false, length = 10)
    private ToolKind kind;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, length = 200)
    private String description;

    @Column(nullable = false, length = 30)
    private String icon;

    /** Null for built-in tools. */
    @Column(length = 500)
    private String url;

    @Column(nullable = false, length = 10)
    private ToolAccess access;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false)
    private int position;

    @Version
    @Setter(AccessLevel.NONE)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Tool(String slug, ToolKind kind, String name, String description, String icon, String url,
                ToolAccess access, int position, Instant createdAt) {
        this.slug = slug;
        this.kind = kind;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.url = url;
        this.access = access;
        this.enabled = true;
        this.position = position;
        this.createdAt = createdAt;
    }

    public boolean isBuiltIn() {
        return kind == ToolKind.BUILT_IN;
    }
}
