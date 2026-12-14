package com.recipefinder.recipe;

import com.recipefinder.auth.AuthUtils;
import com.recipefinder.common.ExternalServiceException;
import com.recipefinder.favourite.FavouriteStore;
import com.recipefinder.finder.FinderService;
import com.recipefinder.finder.FinderService.Mode;
import com.recipefinder.finder.PantryMatch;
import com.recipefinder.history.RecentlyViewed;
import com.recipefinder.mealdb.MealDbCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@Tag(name = "Recipes")
public class RecipeController {

    private final FinderService finder;
    private final RecipeService recipes;
    private final MealDbCatalog catalog;
    private final FavouriteStore favourites;
    private final RecentlyViewed history;

    public RecipeController(FinderService finder, RecipeService recipes, MealDbCatalog catalog,
            FavouriteStore favourites, RecentlyViewed history) {
        this.finder = finder;
        this.recipes = recipes;
        this.catalog = catalog;
        this.favourites = favourites;
        this.history = history;
    }

    @GetMapping("/api/recipes/search")
    @Operation(summary = "Find recipes: from your pantry (default), by name, by category or by cuisine")
    public FinderService.Result search(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "PANTRY") Mode mode, @RequestParam(required = false) String q,
            @RequestParam(required = false) @Min(5) @Max(1440) Integer maxMinutes,
            @RequestParam(required = false) @Min(0) @Max(20) Integer maxMissing,
            @RequestParam(required = false) String category, @RequestParam(required = false) String area) {
        return finder.find(AuthUtils.userId(jwt), new FinderService.Query(mode, q, maxMinutes, maxMissing, category, area));
    }

    @GetMapping("/api/recipes/{ref}")
    @Operation(summary = "Recipe with what you have, what's missing and substitutes; records it as viewed")
    public RecipeService.RecipeDetail detail(@AuthenticationPrincipal Jwt jwt, @PathVariable String ref) {
        return recipes.detail(AuthUtils.userId(jwt), ref);
    }

    public record Meta(List<String> categories, List<String> areas) {
    }

    @GetMapping("/api/recipes/meta")
    @Operation(summary = "Categories and cuisines for the filters")
    public Meta meta() {
        try {
            return new Meta(catalog.categories(), catalog.areas());
        } catch (ExternalServiceException e) {
            return new Meta(List.of(), List.of());
        }
    }

    @GetMapping("/api/recipes/recent")
    public List<RecentlyViewed.Entry> recent(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "8") @Min(1) @Max(30) int limit) {
        return history.list(AuthUtils.userId(jwt), limit);
    }

    @DeleteMapping("/api/recipes/recent/{ref}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forget(@AuthenticationPrincipal Jwt jwt, @PathVariable String ref) {
        history.forget(AuthUtils.userId(jwt), RecipeRef.parse(ref).toString());
    }

    @GetMapping("/api/favourites")
    @Operation(summary = "Favourite recipes (from saved copies, so this works even if TheMealDB is down)")
    public List<FinderService.RecipeCard> favourites(@AuthenticationPrincipal Jwt jwt) {
        Long user = AuthUtils.userId(jwt);
        PantryMatch match = recipes.matcher(user);
        return favourites.all(user).stream().map(r -> {
            PantryMatch.Result m = match.match(r);
            return new FinderService.RecipeCard(r.ref(), r.title(), r.thumbUrl(), r.category(), r.area(), r.source(),
                    r.minutes(), r.minutesEstimated(), r.ingredients().size(), m.have(), m.missing(), m.coverage(), true);
        }).toList();
    }

    @PutMapping("/api/favourites/{ref}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Save as favourite (stores a copy of the recipe)")
    public void favourite(@AuthenticationPrincipal Jwt jwt, @PathVariable String ref) {
        Long user = AuthUtils.userId(jwt);
        favourites.save(user, recipes.load(user, ref).recipe());
    }

    @DeleteMapping("/api/favourites/{ref}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfavourite(@AuthenticationPrincipal Jwt jwt, @PathVariable String ref) {
        favourites.remove(AuthUtils.userId(jwt), RecipeRef.parse(ref).toString());
    }

    @GetMapping("/api/substitutes")
    @Operation(summary = "Substitutes for an ingredient")
    public List<Substitutes.Substitute> substitutes(@RequestParam String ingredient) {
        return Substitutes.forIngredient(Ingredients.normalize(ingredient));
    }

}
