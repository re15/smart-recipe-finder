package com.recipefinder.mealdb;

import com.recipefinder.recipe.Recipe;
import java.util.List;
import java.util.Optional;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

/**
 * Cached view of TheMealDB. Recipes rarely change, so lookups are kept for a day and lists for six
 * hours (see CacheConfig). Failures are not cached, so the next request tries again.
 */
@Service
public class MealDbCatalog {

    private final MealDbClient client;

    public MealDbCatalog(MealDbClient client) {
        this.client = client;
    }

    @Cacheable(cacheNames = CacheConfig.RECIPES, unless = "#result == null")
    public Optional<Recipe> recipe(String mealDbId) {
        return client.lookup(mealDbId);
    }

    @Cacheable(cacheNames = CacheConfig.FILTERS, key = "'i:' + #apiIngredient")
    public List<Recipe.Stub> byIngredient(String apiIngredient) {
        return client.filterByIngredient(apiIngredient);
    }

    @Cacheable(cacheNames = CacheConfig.FILTERS, key = "'c:' + #category")
    public List<Recipe.Stub> byCategory(String category) {
        return client.filterByCategory(category);
    }

    @Cacheable(cacheNames = CacheConfig.FILTERS, key = "'a:' + #area")
    public List<Recipe.Stub> byArea(String area) {
        return client.filterByArea(area);
    }

    @Cacheable(cacheNames = CacheConfig.SEARCHES, key = "#query.toLowerCase()")
    public List<Recipe> search(String query) {
        return client.searchByName(query);
    }

    @Cacheable(cacheNames = CacheConfig.LISTS, key = "'categories'")
    public List<String> categories() {
        return client.categories();
    }

    @Cacheable(cacheNames = CacheConfig.LISTS, key = "'areas'")
    public List<String> areas() {
        return client.areas();
    }

    @Cacheable(cacheNames = CacheConfig.LISTS, key = "'ingredients'")
    public List<String> ingredients() {
        return client.ingredients();
    }
}
