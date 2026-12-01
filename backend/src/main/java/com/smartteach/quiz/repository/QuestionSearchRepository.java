package com.smartteach.quiz.repository;

import com.smartteach.quiz.dto.TagCountResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Searches the questions of one teacher's quizzes. Plain SQL rather than JPQL: it uses PostgreSQL
 * features (tsvector, arrays, unnest) and its WHERE clause depends on which filters are given.
 * Every query is limited to {@code quizzes.owner_id}, which is how a teacher only sees their own.
 */
@Repository
@RequiredArgsConstructor
public class QuestionSearchRepository {

    /**
     * Turns the typed text into a prefix query: {@code "Phương trì" -> 'phuong':* & 'tri':*}, so results
     * show while the teacher is still typing. The text is split after unaccent(), keeping only
     * letters and digits, because unaccent() maps some characters to punctuation (ʼ -> ', ½ -> 1/2)
     * that would otherwise break the tsquery syntax. Text with no letters gives a NULL query, which
     * matches nothing.
     */
    private static final String SEARCH_CTE = """
            with search as (
                select to_tsquery('simple', string_agg(word || ':*', ' & ')) as query
                from regexp_split_to_table(immutable_unaccent(:text), '[^[:alnum:]]+') as word
                where word <> ''
            )
            """;

    private static final String FROM = " from questions q join quizzes z on z.id = q.quiz_id";

    /**
     * Recently edited quizzes first, each in its own question order, as on the quiz list. Not
     * {@code q.id desc}: with a LIMIT, PostgreSQL then walks the primary key backwards through every
     * teacher's questions until it finds 10 of this teacher's, 60 ms instead of 1 ms for a teacher who
     * signed up early (docs/perf/question-bank-explain.sql). This order starts from the
     * (owner_id, updated_at) index of quizzes instead.
     */
    private static final String QUIZ_ORDER = "z.updated_at desc, q.quiz_id desc, q.position";

    private final NamedParameterJdbcTemplate jdbc;

    /**
     * @param text free text, or null for no text filter
     * @param kind stored kind value ({@code short_text}), or null
     * @param tag  normalized tag, or null
     * @return question ids, best text match first, then in {@link #QUIZ_ORDER}
     */
    public Page<Long> search(Long ownerId, String text, String kind, String tag, Pageable pageable) {
        MapSqlParameterSource params = new MapSqlParameterSource("ownerId", ownerId)
                .addValue("limit", pageable.getPageSize())
                .addValue("offset", pageable.getOffset());
        StringBuilder where = new StringBuilder(" where z.owner_id = :ownerId");
        if (kind != null) {
            where.append(" and q.kind = :kind");
            params.addValue("kind", kind);
        }
        if (tag != null) {
            // @> ("contains") is the array operator the GIN index on tags supports.
            where.append(" and q.tags @> array[cast(:tag as varchar)]");
            params.addValue("tag", tag);
        }

        String select;
        String count;
        if (text == null) {
            select = "select q.id" + FROM + where + " order by " + QUIZ_ORDER;
            count = "select count(*)" + FROM + where;
        } else {
            params.addValue("text", text);
            String textWhere = where + " and q.search_vector @@ (select query from search)";
            select = SEARCH_CTE + "select q.id" + FROM + textWhere
                    + " order by ts_rank(q.search_vector, (select query from search)) desc, " + QUIZ_ORDER;
            count = SEARCH_CTE + "select count(*)" + FROM + textWhere;
        }

        List<Long> ids = jdbc.queryForList(select + " limit :limit offset :offset", params, Long.class);
        // The count query is skipped when this page already shows the end of the results.
        return PageableExecutionUtils.getPage(ids, pageable, () -> jdbc.queryForObject(count, params, Long.class));
    }

    /** The teacher's tags, most used first. */
    public List<TagCountResponse> tagCounts(Long ownerId, int limit) {
        String sql = """
                select t.tag, count(*) as question_count
                from questions q
                join quizzes z on z.id = q.quiz_id
                cross join unnest(q.tags) as t(tag)
                where z.owner_id = :ownerId
                group by t.tag
                order by question_count desc, t.tag
                limit :limit""";
        return jdbc.query(sql, new MapSqlParameterSource("ownerId", ownerId).addValue("limit", limit),
                (rs, row) -> new TagCountResponse(rs.getString("tag"), rs.getLong("question_count")));
    }
}
