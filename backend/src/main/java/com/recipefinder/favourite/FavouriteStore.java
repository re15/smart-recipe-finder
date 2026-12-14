package com.recipefinder.favourite;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipefinder.recipe.Recipe;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Favourites keep a JSON snapshot of the recipe, so the favourites page (and those recipes) still
 * work when TheMealDB is down, and a recipe that disappears upstream isn't lost.
 */
@Repository
public class FavouriteStore {

    private static final Logger log = LoggerFactory.getLogger(FavouriteStore.class);

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public FavouriteStore(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public void save(Long userId, Recipe recipe) {
        jdbc.update("""
                INSERT INTO favourites (user_id, recipe_ref, title, thumb_url, snapshot)
                VALUES (:user, :ref, :title, :thumb, :snapshot)
                ON CONFLICT (user_id, recipe_ref) DO UPDATE
                    SET title = excluded.title, thumb_url = excluded.thumb_url, snapshot = excluded.snapshot
                """, Map.of("user", userId, "ref", recipe.ref(), "title", recipe.title(),
                "thumb", recipe.thumbUrl() == null ? "" : recipe.thumbUrl(), "snapshot", write(recipe)));
    }

    public boolean remove(Long userId, String ref) {
        return jdbc.update("DELETE FROM favourites WHERE user_id = :user AND recipe_ref = :ref",
                Map.of("user", userId, "ref", ref)) > 0;
    }

    public Set<String> refs(Long userId) {
        return new HashSet<>(jdbc.queryForList("SELECT recipe_ref FROM favourites WHERE user_id = :user",
                Map.of("user", userId), String.class));
    }

    public List<Recipe> all(Long userId) {
        return jdbc.query("SELECT snapshot FROM favourites WHERE user_id = :user ORDER BY created_at DESC",
                Map.of("user", userId), (rs, i) -> read(rs.getString(1))).stream().filter(java.util.Objects::nonNull).toList();
    }

    public Optional<Recipe> snapshot(Long userId, String ref) {
        return jdbc.query("SELECT snapshot FROM favourites WHERE user_id = :user AND recipe_ref = :ref",
                Map.of("user", userId, "ref", ref), (rs, i) -> read(rs.getString(1))).stream()
                .filter(java.util.Objects::nonNull).findFirst();
    }

    private String write(Recipe recipe) {
        try {
            return json.writeValueAsString(recipe);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Recipe read(String snapshot) {
        if (snapshot == null) {
            return null;
        }
        try {
            return json.readValue(snapshot, Recipe.class);
        } catch (JsonProcessingException e) {
            log.warn("Unreadable favourite snapshot: {}", e.getMessage());
            return null;
        }
    }
}
