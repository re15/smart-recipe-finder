package com.recipefinder.shopping;

import com.recipefinder.common.BadRequestException;
import com.recipefinder.common.NotFoundException;
import com.recipefinder.finder.PantryMatch;
import com.recipefinder.pantry.PantryService;
import com.recipefinder.recipe.Aisles;
import com.recipefinder.recipe.Ingredients;
import com.recipefinder.recipe.Recipe;
import com.recipefinder.recipe.RecipeService;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShoppingService {

    private final ShoppingRepository items;
    private final RecipeService recipes;
    private final PantryService pantry;

    public ShoppingService(ShoppingRepository items, RecipeService recipes, PantryService pantry) {
        this.items = items;
        this.recipes = recipes;
        this.pantry = pantry;
    }

    public record ItemResponse(Long id, String name, String measures, String forRecipes, String aisle, boolean checked) {
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> list(Long userId) {
        return items.findByUserId(userId).stream()
                .sorted(Comparator.comparingInt((ShoppingItem i) -> Aisles.ORDER.indexOf(i.getAisle()))
                        .thenComparing(ShoppingItem::isChecked).thenComparing(ShoppingItem::getName, String.CASE_INSENSITIVE_ORDER))
                .map(ShoppingService::toResponse).toList();
    }

    /**
     * Adds a recipe's ingredients: by default the ones missing from the pantry, or the names given.
     * The same ingredient from several recipes becomes one line with all the measures.
     */
    @Transactional
    public List<ItemResponse> addFromRecipe(Long userId, String ref, List<String> onlyThese) {
        Recipe recipe = recipes.load(userId, ref).recipe();
        PantryMatch match = recipes.matcher(userId);
        Set<String> wanted = onlyThese == null ? null
                : onlyThese.stream().map(Ingredients::normalize).collect(Collectors.toSet());
        int added = 0;
        for (Recipe.Ingredient i : recipe.ingredients()) {
            String n = i.normalized();
            boolean include = wanted != null ? wanted.contains(n) : !match.has(n);
            if (include) {
                merge(userId, i.name(), i.measure(), recipe.title());
                added++;
            }
        }
        if (added == 0) {
            throw new BadRequestException(wanted == null ? "You already have everything for this recipe" : "Nothing selected");
        }
        return list(userId);
    }

    @Transactional
    public List<ItemResponse> addManual(Long userId, String name, String measure) {
        merge(userId, name.trim(), measure, null);
        return list(userId);
    }

    @Transactional
    public ItemResponse setChecked(Long userId, Long id, boolean checked) {
        ShoppingItem item = find(userId, id);
        item.setChecked(checked);
        return toResponse(item);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        items.delete(find(userId, id));
    }

    @Transactional
    public void clearChecked(Long userId) {
        items.deleteAll(items.findByUserId(userId).stream().filter(ShoppingItem::isChecked).toList());
    }

    /** Bought it: checked items go into the pantry and leave the list. */
    @Transactional
    public int moveCheckedToPantry(Long userId) {
        List<ShoppingItem> bought = items.findByUserId(userId).stream().filter(ShoppingItem::isChecked).toList();
        if (!bought.isEmpty()) {
            pantry.add(userId, bought.stream().map(ShoppingItem::getName).collect(Collectors.joining(",")));
            items.deleteAll(bought);
        }
        return bought.size();
    }

    private void merge(Long userId, String name, String measure, String recipeTitle) {
        String normalized = Ingredients.normalize(name);
        if (normalized.isEmpty()) {
            throw new BadRequestException("Enter an item");
        }
        ShoppingItem item = items.findByUserIdAndNormalized(userId, normalized).orElseGet(() -> {
            ShoppingItem fresh = new ShoppingItem();
            fresh.setUserId(userId);
            fresh.setName(name);
            fresh.setNormalized(normalized);
            fresh.setAisle(Aisles.of(normalized));
            return fresh;
        });
        item.setMeasures(join(item.getMeasures(), measure, " + ", 500));
        item.setForRecipes(join(item.getForRecipes(), recipeTitle, ", ", 500));
        item.setChecked(false);
        items.save(item);
    }

    /** Appends a value unless it's already there; keeps within the column size. */
    static String join(String existing, String value, String separator, int max) {
        if (value == null || value.isBlank()) {
            return existing;
        }
        LinkedHashSet<String> parts = new LinkedHashSet<>();
        if (existing != null && !existing.isBlank()) {
            parts.addAll(Arrays.asList(existing.split(java.util.regex.Pattern.quote(separator))));
        }
        parts.add(value.trim());
        String joined = String.join(separator, parts);
        return joined.length() > max ? joined.substring(0, max - 1) + "…" : joined;
    }

    private ShoppingItem find(Long userId, Long id) {
        return items.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Item not found"));
    }

    private static ItemResponse toResponse(ShoppingItem i) {
        return new ItemResponse(i.getId(), i.getName(), i.getMeasures(), i.getForRecipes(), i.getAisle(), i.isChecked());
    }
}
