package com.recipefinder.myrecipe;

import com.recipefinder.common.NotFoundException;
import com.recipefinder.recipe.Recipe;
import com.recipefinder.recipe.RecipeRef;
import com.recipefinder.recipe.Steps;
import com.recipefinder.recipe.TimeEstimator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MyRecipeService {

    private final UserRecipeRepository recipes;
    private final NamedParameterJdbcTemplate jdbc;

    public MyRecipeService(UserRecipeRepository recipes, NamedParameterJdbcTemplate jdbc) {
        this.recipes = recipes;
        this.jdbc = jdbc;
    }

    public record IngredientLine(@NotBlank @Size(max = 100) String name, @Size(max = 100) String measure) {
    }

    public record MyRecipeRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 60) String category,
            @Size(max = 60) String area,
            @Size(max = 20000) String instructions,
            @Min(1) @Max(2880) Integer minutes,
            @Min(1) @Max(100) Integer servings,
            @Size(max = 1000) @Pattern(regexp = "^$|^https?://.+", message = "must start with http:// or https://") String imageUrl,
            @Size(max = 1000) @Pattern(regexp = "^$|^https?://.+", message = "must start with http:// or https://") String sourceUrl,
            @NotEmpty(message = "add at least one ingredient") @Size(max = 40) List<@Valid IngredientLine> ingredients) {
    }

    @Transactional(readOnly = true)
    public List<Recipe> all(Long ownerId) {
        return recipes.findByOwnerIdOrderByTitleAsc(ownerId).stream().map(MyRecipeService::toRecipe).toList();
    }

    @Transactional(readOnly = true)
    public Recipe get(Long ownerId, long id) {
        return toRecipe(find(ownerId, id));
    }

    @Transactional
    public Recipe create(Long ownerId, MyRecipeRequest request) {
        UserRecipe r = new UserRecipe();
        r.setOwnerId(ownerId);
        apply(r, request);
        return toRecipe(recipes.save(r));
    }

    @Transactional
    public Recipe update(Long ownerId, long id, MyRecipeRequest request) {
        UserRecipe r = find(ownerId, id);
        apply(r, request);
        recipes.flush();
        return toRecipe(r);
    }

    @Transactional
    public void delete(Long ownerId, long id) {
        recipes.delete(find(ownerId, id));
        // Favourites and history point at it by reference; remove them too.
        Map<String, Object> p = Map.of("user", ownerId, "ref", RecipeRef.mine(id));
        jdbc.update("DELETE FROM favourites WHERE user_id = :user AND recipe_ref = :ref", p);
        jdbc.update("DELETE FROM recently_viewed WHERE user_id = :user AND recipe_ref = :ref", p);
    }

    private UserRecipe find(Long ownerId, long id) {
        return recipes.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> new NotFoundException("Recipe not found"));
    }

    private static void apply(UserRecipe r, MyRecipeRequest q) {
        r.setTitle(q.title().trim());
        r.setCategory(blankToNull(q.category()));
        r.setArea(blankToNull(q.area()));
        r.setInstructions(q.instructions() == null ? "" : q.instructions().trim());
        r.setMinutes(q.minutes());
        r.setServings(q.servings());
        r.setImageUrl(blankToNull(q.imageUrl()));
        r.setSourceUrl(blankToNull(q.sourceUrl()));
        r.getIngredients().clear();
        q.ingredients().forEach(i -> r.getIngredients().add(new UserRecipe.Line(i.name().trim(), blankToNull(i.measure()))));
    }

    static Recipe toRecipe(UserRecipe r) {
        List<Recipe.Ingredient> ingredients = r.getIngredients().stream()
                .map(l -> new Recipe.Ingredient(l.getName(), l.getMeasure())).toList();
        List<String> steps = Steps.split(r.getInstructions());
        boolean estimated = r.getMinutes() == null;
        int minutes = estimated ? TimeEstimator.estimate(steps, ingredients.size()).minutes() : r.getMinutes();
        return new Recipe(RecipeRef.mine(r.getId()), Recipe.Source.MINE, r.getTitle(), r.getCategory(), r.getArea(),
                r.getImageUrl(), List.of(), ingredients, steps, null, r.getSourceUrl(), r.getServings(), minutes, estimated);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
