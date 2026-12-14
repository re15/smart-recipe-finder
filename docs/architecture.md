# Architecture

## Packages

| Package | Responsibility |
|---|---|
| `auth` | Registration, login (JWT), profile and the "assume staples" setting |
| `recipe` | The `Recipe` model, `Ingredients` (normalise / covers / staples), `TimeEstimator`, `Steps`, `Aisles`, `Substitutes`, `RecipeService`, `RecipeController` |
| `mealdb` | `MealDbClient` (HTTP, JSON mapping, retries, concurrency limit), `MealDbCatalog` (cached methods), `CacheConfig` |
| `finder` | `FinderService` (search modes, fan-out, ranking, filters) and `PantryMatch` |
| `pantry` | Kitchen ingredients and suggestions |
| `myrecipe` | The user's own recipes |
| `favourite`, `history` | Favourites with JSON snapshots, recently viewed (last 30) |
| `shopping` | Shopping list with merging, aisles and move-to-pantry |
| `demo` | Seeds the demo account |
| `common`, `config` | Errors (RFC 7807), security, CORS, SPA routing |

## Data model

```mermaid
erDiagram
    users ||--o{ pantry_items : has
    users ||--o{ user_recipes : writes
    user_recipes ||--o{ user_recipe_ingredients : lists
    users ||--o{ favourites : saves
    users ||--o{ recently_viewed : views
    users ||--o{ shopping_items : buys

    users {
        bigint id
        text email
        boolean assume_staples
    }
    pantry_items {
        bigint id
        text name
        text normalized
    }
    favourites {
        text recipe_ref
        text snapshot "JSON copy of the recipe"
    }
    shopping_items {
        text name
        text measures
        text for_recipes
        text aisle
        boolean checked
    }
```

Recipes from TheMealDB are referenced as `mealdb:<id>` and never copied into the database, except as the favourite snapshot. Own recipes are `mine:<id>`.

## How a pantry search works

```mermaid
sequenceDiagram
    participant UI
    participant F as FinderService
    participant C as MealDbCatalog (cached)
    participant M as TheMealDB
    UI->>F: GET /api/recipes/search
    F->>F: load kitchen, normalise names
    F->>C: ingredient list (24 h cache)
    F->>F: map each item to TheMealDB names<br/>(exact + up to 2 starting with it)
    par one call per name, max 4 at a time
        F->>C: filter.php?i=chicken
        C->>M: (on cache miss)
    and
        F->>C: filter.php?i=garlic
    end
    F->>F: rank recipe ids by how many<br/>kitchen items they appear under
    par top 30
        F->>C: lookup.php?i=<id> (24 h cache)
    end
    F->>F: add own recipes, match every ingredient,<br/>apply filters, sort by missing then coverage
    F-->>UI: recipes + warnings
```

If TheMealDB fails part-way, the results that did arrive are used, favourites are added from their snapshots, and a warning explains that results may be incomplete.
