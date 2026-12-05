package com.smartteach.rag.repository;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * The chunks and their vectors, with plain SQL: vectors are sent as pgvector's text form
 * {@code '[0.1,0.2,...]'} and compared with {@code <=>}, the cosine distance.
 */
@Repository
@RequiredArgsConstructor
public class ChunkStore {

    /** Any fixed number; only the help guide loader takes this lock. */
    private static final long GUIDE_LOCK = 24_0001L;

    private final JdbcTemplate jdbc;

    public void insert(long documentId, List<String> contents, List<float[]> vectors) {
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < contents.size(); i++) {
            rows.add(new Object[] {documentId, i, contents.get(i), toVector(vectors.get(i))});
        }
        jdbc.batchUpdate(
                "INSERT INTO kb_chunks (document_id, position, content, embedding) VALUES (?, ?, ?, ?::vector)", rows);
    }

    /**
     * The chunks closest in meaning to the question, from one teacher's documents or, when
     * {@code ownerId} is null, from the help guide. Only vectors of the current model are comparable.
     */
    public List<Passage> nearest(Long ownerId, String model, float[] query, int limit) {
        List<Object> args = new ArrayList<>();
        if (ownerId != null) {
            args.add(ownerId);
        }
        args.addAll(List.of(model, toVector(query), limit));
        String sql = """
                SELECT d.title, c.content
                FROM kb_chunks c
                JOIN kb_documents d ON d.id = c.document_id
                WHERE %s AND d.embedding_model = ?
                ORDER BY c.embedding <=> ?::vector
                LIMIT ?""".formatted(ownerId == null ? "d.owner_id IS NULL" : "d.owner_id = ?");
        return jdbc.query(sql, (rs, row) -> new Passage(rs.getString("title"), rs.getString("content")),
                args.toArray());
    }

    /**
     * Held until the transaction ends, so two instances starting together do not both rewrite the
     * guide and trip over its unique titles.
     */
    public void lockGuide() {
        jdbc.queryForList("SELECT pg_advisory_xact_lock(?)", GUIDE_LOCK);
    }

    static String toVector(float[] vector) {
        StringBuilder text = new StringBuilder(vector.length * 12).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(vector[i]);
        }
        return text.append(']').toString();
    }
}
