package ma.kouzina.api.challenge;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import ma.kouzina.api.challenge.ChallengeDtos.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Read projections aggregate only the requested page; no entity graph or N+1 queries. All input is bound. */
@Repository
public class ChallengeRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public ChallengeRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final String FILTER = """
            FROM community_challenges c JOIN users u ON u.id = c.author_id
            WHERE NOT c.hidden
              AND (:q = '' OR to_tsvector('simple', c.title || ' ' || c.description) @@ plainto_tsquery('simple', :q))
              AND (:budget < 0 OR c.target_cost_centimes <= :budget * c.servings)
            """;
    private static final String SUMMARY = """
            SELECT p.*, count(t.id) AS trial_count, avg(t.rating)::double precision AS average_rating,
                   round(avg(t.cost_centimes::numeric / t.servings))::bigint AS average_cost
            FROM selected p LEFT JOIN challenge_trials t ON t.challenge_id = p.id
            GROUP BY p.id, p.author_id, p.author_name, p.title, p.description, p.servings,
                     p.cook_minutes, p.target_cost_centimes, p.video_url, p.created_at
            ORDER BY p.created_at DESC, p.id DESC
            """;
    private static final RowMapper<Summary> SUMMARY_MAPPER = (rs, row) -> new Summary(
            rs.getLong("id"), rs.getLong("author_id"), rs.getString("author_name"), rs.getString("title"),
            rs.getString("description"), rs.getInt("servings"), rs.getInt("cook_minutes"),
            rs.getLong("target_cost_centimes"), rs.getString("video_url"), rs.getTimestamp("created_at").toInstant(),
            rs.getLong("trial_count"), rs.getObject("average_rating", Double.class),
            rs.getObject("average_cost", Long.class));

    public long count(String q, long budget) {
        return jdbc.queryForObject("SELECT count(*) " + FILTER, Map.of("q", q, "budget", budget), Long.class);
    }
    public List<Summary> page(String q, long budget, int page, int size) {
        return jdbc.query("WITH selected AS (SELECT c.id,c.author_id,u.display_name AS author_name,c.title,"
                + "c.description,c.servings,c.cook_minutes,c.target_cost_centimes,c.video_url,c.created_at "
                + FILTER + " ORDER BY c.created_at DESC,c.id DESC LIMIT :size OFFSET :offset) " + SUMMARY,
                Map.of("q", q, "budget", budget, "size", size, "offset", page * size), SUMMARY_MAPPER);
    }
    public Optional<Summary> find(long id) {
        return jdbc.query("""
                WITH selected AS (SELECT c.id,c.author_id,u.display_name AS author_name,c.title,c.description,
                c.servings,c.cook_minutes,c.target_cost_centimes,c.video_url,c.created_at
                FROM community_challenges c JOIN users u ON u.id=c.author_id WHERE c.id=:id AND NOT c.hidden)
                """ + SUMMARY, Map.of("id", id), SUMMARY_MAPPER).stream().findFirst();
    }
    public List<String> ingredients(long id) { return lines("challenge_ingredients", id); }
    public List<String> steps(long id) { return lines("challenge_steps", id); }
    private List<String> lines(String table, long id) {
        // Table is a private constant selected by the two methods above, never user input.
        return jdbc.queryForList("SELECT content FROM " + table + " WHERE challenge_id=:id ORDER BY position",
                Map.of("id", id), String.class);
    }
    public List<Trial> trials(long id, int page, int size) {
        return jdbc.query("""
                SELECT t.*, u.display_name FROM challenge_trials t JOIN users u ON u.id=t.user_id
                WHERE t.challenge_id=:id ORDER BY t.created_at DESC,t.id DESC LIMIT :size OFFSET :offset
                """, Map.of("id", id, "size", size, "offset", page * size), (rs, row) -> new Trial(
                rs.getLong("id"), rs.getLong("user_id"), rs.getString("display_name"), rs.getInt("rating"),
                rs.getLong("cost_centimes"), rs.getInt("servings"), rs.getString("note"), rs.getString("video_url"),
                rs.getTimestamp("created_at").toInstant()));
    }
    public SaveTrial mine(long id, long userId) {
        return jdbc.query("SELECT * FROM challenge_trials WHERE challenge_id=:id AND user_id=:user",
                Map.of("id", id, "user", userId), (rs, row) -> new SaveTrial(rs.getInt("rating"),
                        rs.getLong("cost_centimes"), rs.getInt("servings"), rs.getString("note"),
                        rs.getString("video_url"))).stream().findFirst().orElse(null);
    }
    public long insert(long userId, CreateChallenge value) {
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("user", userId)
                .addValue("title", value.title()).addValue("description", value.description())
                .addValue("servings", value.servings()).addValue("minutes", value.cookMinutes())
                .addValue("cost", value.targetCostCentimes()).addValue("video", value.videoUrl());
        long id = jdbc.queryForObject("""
                INSERT INTO community_challenges(author_id,title,description,servings,cook_minutes,target_cost_centimes,video_url)
                VALUES (:user,:title,:description,:servings,:minutes,:cost,:video) RETURNING id
                """, p, Long.class);
        insertLines("challenge_ingredients", id, value.ingredients());
        insertLines("challenge_steps", id, value.steps());
        return id;
    }
    private void insertLines(String table, long id, List<String> lines) {
        MapSqlParameterSource[] batch = new MapSqlParameterSource[lines.size()];
        for (int i = 0; i < lines.size(); i++) batch[i] = new MapSqlParameterSource()
                .addValue("id", id).addValue("position", i).addValue("content", lines.get(i));
        jdbc.batchUpdate("INSERT INTO " + table + "(challenge_id,position,content) VALUES (:id,:position,:content)", batch);
    }
    public void saveTrial(long id, long userId, SaveTrial value) {
        jdbc.update("""
                INSERT INTO challenge_trials(challenge_id,user_id,rating,cost_centimes,servings,note,video_url)
                VALUES (:id,:user,:rating,:cost,:servings,:note,:video)
                ON CONFLICT (challenge_id,user_id) DO UPDATE SET rating=EXCLUDED.rating,
                cost_centimes=EXCLUDED.cost_centimes,servings=EXCLUDED.servings,note=EXCLUDED.note,
                video_url=EXCLUDED.video_url,updated_at=now()
                """, new MapSqlParameterSource().addValue("id", id).addValue("user", userId)
                .addValue("rating", value.rating()).addValue("cost", value.costCentimes())
                .addValue("servings", value.servings()).addValue("note", value.note()).addValue("video", value.videoUrl()));
    }
    public void hide(long id) { jdbc.update("UPDATE community_challenges SET hidden=true WHERE id=:id", Map.of("id", id)); }
}
