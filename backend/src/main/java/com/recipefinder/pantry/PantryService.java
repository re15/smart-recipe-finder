package com.recipefinder.pantry;

import com.recipefinder.common.BadRequestException;
import com.recipefinder.common.NotFoundException;
import com.recipefinder.mealdb.MealDbCatalog;
import com.recipefinder.recipe.Ingredients;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PantryService {

    static final int MAX_ITEMS = 60;

    private final PantryRepository pantry;
    private final MealDbCatalog catalog;

    public PantryService(PantryRepository pantry, MealDbCatalog catalog) {
        this.pantry = pantry;
        this.catalog = catalog;
    }

    public record PantryItemResponse(Long id, String name, String normalized) {
    }

    @Transactional(readOnly = true)
    public List<PantryItemResponse> list(Long userId) {
        return pantry.findByUserIdOrderByNameAsc(userId).stream()
                .map(p -> new PantryItemResponse(p.getId(), p.getName(), p.getNormalized())).toList();
    }

    /** Adds one or more comma-separated items; duplicates ("Tomatoes" after "tomato") are ignored. */
    @Transactional
    public List<PantryItemResponse> add(Long userId, String input) {
        List<String> names = new ArrayList<>();
        for (String part : input.split("[,;\\n]")) {
            String name = part.trim().replaceAll("\\s+", " ");
            if (!name.isEmpty()) {
                names.add(name.length() > 100 ? name.substring(0, 100) : name);
            }
        }
        if (names.isEmpty()) {
            throw new BadRequestException("Enter an ingredient");
        }
        if (pantry.countByUserId(userId) + names.size() > MAX_ITEMS) {
            throw new BadRequestException("Your kitchen can hold up to " + MAX_ITEMS + " ingredients");
        }
        for (String name : names) {
            String normalized = Ingredients.normalize(name);
            if (normalized.isEmpty() || pantry.findByUserIdAndNormalized(userId, normalized).isPresent()) {
                continue;
            }
            pantry.save(new PantryItem(userId, capitalise(name), normalized));
        }
        return list(userId);
    }

    @Transactional
    public void remove(Long userId, Long id) {
        pantry.delete(pantry.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Ingredient not found")));
    }

    @Transactional
    public void clear(Long userId) {
        pantry.deleteAll(pantry.findByUserIdOrderByNameAsc(userId));
    }

    /** Autocomplete from TheMealDB's ~1,000 ingredient names: prefix matches first. */
    public List<String> suggest(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.length() < 2) {
            return List.of();
        }
        List<String> all = catalog.ingredients();
        List<String> prefix = all.stream().filter(n -> n.toLowerCase(Locale.ROOT).startsWith(q)).sorted().toList();
        List<String> contains = all.stream().filter(n -> !n.toLowerCase(Locale.ROOT).startsWith(q)
                && n.toLowerCase(Locale.ROOT).contains(q)).sorted().toList();
        List<String> out = new ArrayList<>(prefix);
        out.addAll(contains);
        return out.subList(0, Math.min(10, out.size()));
    }

    private static String capitalise(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
