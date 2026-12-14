package com.recipefinder.history;

import com.recipefinder.recipe.Recipe;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Last recipes opened, one row per recipe (upsert), trimmed to the newest 30. */
@Repository
public class RecentlyViewed {

    static final int KEEP = 30;

    private final NamedParameterJdbcTemplate jdbc;

    public RecentlyViewed(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Entry(String ref, String title, String thumbUrl, Instant viewedAt) {
    }

    public void record(Long userId, Recipe recipe) {
        Map<String, Object> p = Map.of("user", userId, "ref", recipe.ref(), "title", recipe.title(),
                "thumb", recipe.thumbUrl() == null ? "" : recipe.thumbUrl(), "keep", KEEP);
        jdbc.update("""
                INSERT INTO recently_viewed (user_id, recipe_ref, title, thumb_url, viewed_at)
                VALUES (:user, :ref, :title, :thumb, now())
                ON CONFLICT (user_id, recipe_ref) DO UPDATE
                    SET viewed_at = now(), title = excluded.title, thumb_url = excluded.thumb_url
                """, p);
        jdbc.update("""
                DELETE FROM recently_viewed WHERE user_id = :user AND recipe_ref NOT IN (
                    SELECT recipe_ref FROM recently_viewed WHERE user_id = :user ORDER BY viewed_at DESC LIMIT :keep)
                """, p);
    }

    public List<Entry> list(Long userId, int limit) {
        return jdbc.query("""
                SELECT recipe_ref, title, thumb_url, viewed_at FROM recently_viewed
                WHERE user_id = :user ORDER BY viewed_at DESC LIMIT :limit
                """, Map.of("user", userId, "limit", limit), (rs, i) -> new Entry(rs.getString(1), rs.getString(2),
                blank(rs.getString(3)), rs.getTimestamp(4).toInstant()));
    }

    public void forget(Long userId, String ref) {
        jdbc.update("DELETE FROM recently_viewed WHERE user_id = :user AND recipe_ref = :ref", Map.of("user", userId, "ref", ref));
    }

    private static String blank(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    static Timestamp ts(Instant i) {
        return Timestamp.from(i);
    }
}
