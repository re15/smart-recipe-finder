package com.recipefinder.recipe;

import com.recipefinder.auth.AuthService;
import com.recipefinder.common.ExternalServiceException;
import com.recipefinder.common.NotFoundException;
import com.recipefinder.favourite.FavouriteStore;
import com.recipefinder.finder.PantryMatch;
import com.recipefinder.history.RecentlyViewed;
import com.recipefinder.mealdb.MealDbCatalog;
import com.recipefinder.myrecipe.MyRecipeService;
import com.recipefinder.pantry.PantryRepository;
import com.recipefinder.pantry.PantryItem;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RecipeService {

    private final MealDbCatalog catalog;
    private final MyRecipeService myRecipes;
    private final FavouriteStore favourites;
    private final RecentlyViewed history;
    private final PantryRepository pantry;
    private final AuthService auth;

    public RecipeService(MealDbCatalog catalog, MyRecipeService myRecipes, FavouriteStore favourites,
            RecentlyViewed history, PantryRepository pantry, AuthService auth) {
        this.catalog = catalog;
        this.myRecipes = myRecipes;
        this.favourites = favourites;
        this.history = history;
        this.pantry = pantry;
        this.auth = auth;
    }

    public record IngredientView(String name, String measure, boolean have, List<Substitutes.Substitute> substitutes) {
    }

    public record RecipeDetail(Recipe recipe, List<IngredientView> ingredients, int haveCount, int missingCount,
            boolean favourite, boolean fromSavedCopy) {
    }

    public record Loaded(Recipe recipe, boolean fromSavedCopy) {
    }

    /** Loads a recipe; if TheMealDB is down, a favourite's saved copy is used instead. */
    public Loaded load(Long userId, String refValue) {
        RecipeRef ref = RecipeRef.parse(refValue);
        if (ref.source() == Recipe.Source.MINE) {
            return new Loaded(myRecipes.get(userId, Long.parseLong(ref.id())), false);
        }
        try {
            return new Loaded(catalog.recipe(ref.id()).orElseThrow(() -> new NotFoundException("Recipe not found")), false);
        } catch (ExternalServiceException e) {
            return favourites.snapshot(userId, ref.toString()).map(r -> new Loaded(r, true)).orElseThrow(() -> e);
        }
    }

    public PantryMatch matcher(Long userId) {
        List<String> items = pantry.findByUserIdOrderByNameAsc(userId).stream().map(PantryItem::getNormalized).toList();
        return new PantryMatch(items, auth.get(userId).isAssumeStaples());
    }

    public RecipeDetail detail(Long userId, String ref) {
        Loaded loaded = load(userId, ref);
        Recipe recipe = loaded.recipe();
        PantryMatch match = matcher(userId);
        List<IngredientView> views = recipe.ingredients().stream().map(i -> {
            boolean have = match.has(i.normalized());
            return new IngredientView(i.name(), i.measure(), have, have ? List.of() : Substitutes.forIngredient(i.normalized()));
        }).toList();
        int haveCount = (int) views.stream().filter(IngredientView::have).count();
        history.record(userId, recipe);
        return new RecipeDetail(recipe, views, haveCount, views.size() - haveCount,
                favourites.refs(userId).contains(recipe.ref()), loaded.fromSavedCopy());
    }
}
