# 🍳 Smart Recipe Finder

![CI](https://github.com/re15/smart-recipe-finder/actions/workflows/ci.yml/badge.svg)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F)
![React](https://img.shields.io/badge/React-19-61DAFB)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791)

Tell it what's in your kitchen and it finds recipes you can cook, **ranked by how little you'd need to buy**. Each recipe shows which ingredients you have and which you're missing, **suggests substitutes** for the missing ones, and adds them to a **shopping list that merges ingredients across recipes** and groups them by aisle. Your own family recipes are searched alongside ~300 recipes from [TheMealDB](https://www.themealdb.com), and favourites keep working even when TheMealDB is down.

**🔗 Live demo:** _add your deployed URL here_ · log in with **`demo@recipefinder.dev` / `demo1234`** or click *Try the demo account*.

![Finder](docs/screenshots/02-finder.png)

| Recipe: what you have, what's missing, substitutes | Shopping list grouped by aisle |
|---|---|
| ![Recipe](docs/screenshots/04-substitutes.png) | ![Shopping list](docs/screenshots/05-shopping.png) |
| **Browse by cuisine, still matched to your kitchen** | **Add your own recipes** |
| ![Cuisine](docs/screenshots/07-cuisine.png) | ![My recipe](docs/screenshots/08-my-recipe.png) |

---

## Features

- **My kitchen.** Add ingredients as chips (comma-separated, with suggestions from TheMealDB's ingredient list). Tick *"I always have salt, pepper, oil and water"* so staples don't count as missing.
- **What can I cook?** Recipes ranked by fewest missing ingredients, then by how much of the recipe you have. Each card shows a coverage bar, *"6 of 7 ingredients"* and what you'd need to buy.
- **Other ways to search:** by dish name, category or cuisine. Every result is still matched against your kitchen.
- **Filters:** cooking time, maximum missing ingredients, category and cuisine.
- **Cooking time.** TheMealDB has no cooking times, so the app **estimates them from the method** ("simmer for 20–25 minutes", "bake for an hour", "marinate overnight") plus a prep allowance per ingredient. Estimated times are marked with ≈.
- **Recipe page.** Ingredients marked ✓ have / ○ missing, substitutes for missing ones (*"cornstarch → plain flour, twice the amount"*), a step-by-step method you can tick off, and the video link.
- **Shopping list.** Add all missing ingredients, or one at a time. The same ingredient from two recipes becomes one line (*"Onion · 1 + 2, for Chicken soup, Onion bhaji"*). Items are grouped by aisle. Tick what you bought, then **move it to your kitchen** in one click. Copy the list as text.
- **Favourites** with a saved copy of each recipe, **My recipes** (create, edit, delete), and **Recently viewed**.

## Engineering highlights

| Concern | How it's handled |
|---|---|
| **A paid feature, rebuilt on the free API** | TheMealDB's free key only filters by **one** ingredient at a time. The app fans out one filter call per kitchen ingredient (in parallel), counts how many of your ingredients each recipe appears under, looks up the 30 most promising recipes in full, and then matches every ingredient line properly. |
| **Ingredient matching that isn't naive** | `Ingredients.normalize` lowercases, strips accents and descriptors ("2 large tomatoes, chopped" → `tomato`), singularises carefully (olives → olive, but not hummus, asparagus or molasses) and maps synonyms (cilantro → coriander, zucchini → courgette). `covers()` matches whole words in either direction, so *chicken* covers *chicken breast* and *olive oil* covers *extra virgin olive oil*, but *egg* doesn't cover *eggplant*, and *chicken* doesn't cover *chicken stock* or *milk* cover *coconut milk*. |
| **Caching** | Caffeine caches per data type: full recipes 24 h, ingredient filters 6 h, name searches 1 h, lists 24 h. A repeated search makes no outbound calls (the integration test counts requests). A cold pantry search is a few seconds and a warm one about 80 ms. |
| **Being a good API citizen** | A semaphore limits concurrent calls to TheMealDB to 4, timeouts are 8 s, and a 5xx or network error is retried once. A 429 becomes a clear *"try again in a minute"* instead of a stack trace. |
| **Graceful degradation** | If TheMealDB is unavailable, searches still return your own recipes and favourites (from their **saved JSON snapshots**) with a warning, and favourite recipe pages open from the snapshot. Other pages return a clean 503 with an explanation (RFC 7807). |
| **Shopping list merging** | Items are keyed by the normalised name, so "Onions" and "onion" merge; measures are joined (*1 + 2*) and the recipes they're for are listed. Aisles come from a keyword table. |
| **Ownership** | Every query is scoped to the JWT's user. Another user's recipe returns 404, not 403, so its existence isn't revealed. |
| **Testing** | 24 tests. Unit tests cover normalisation, matching rules, time estimation, step splitting, aisles, substitutes and TheMealDB JSON mapping. Integration tests use **Testcontainers PostgreSQL** and a **fake TheMealDB** (JDK `HttpServer`) to cover ranking, caching (request counting), filters, an outage with favourites still working, the shopping list round trip, validation and access control. |

## Architecture

```mermaid
flowchart LR
    UI[React SPA] -->|JWT| API[REST controllers]
    API --> FS[FinderService<br/>fan-out + ranking]
    FS --> PM[PantryMatch<br/>Ingredients.normalize / covers]
    FS --> CAT[MealDbCatalog<br/>Caffeine caches]
    CAT --> CL[MealDbClient<br/>semaphore, retry, timeouts]
    CL --> MDB[(TheMealDB API)]
    API --> RS[RecipeService<br/>detail, substitutes] --> CAT
    RS --> FAV[Favourites<br/>JSON snapshots]
    API --> SH[ShoppingService<br/>merge by normalised name]
    FS & RS & SH & FAV --> DB[(PostgreSQL)]
```

See [docs/architecture.md](docs/architecture.md) for the data model and how a pantry search works step by step.

## Tech stack

**Backend:** Java 17 · Spring Boot 3.5 (Web, Data JPA, JDBC, Security / OAuth2 Resource Server, Validation, Cache) · Caffeine · `RestClient` · PostgreSQL · Flyway · springdoc-openapi
**Frontend:** React 19 · Vite · React Router
**Testing:** JUnit 5 · AssertJ · MockMvc · Testcontainers · JDK `HttpServer` as a fake TheMealDB
**DevOps:** Docker · docker-compose · GitHub Actions · Render + Neon, all free tiers

## Run it locally

**Docker:** `docker compose up --build`, then open http://localhost:8095

**Without Docker** (Java 17, Node 20+, PostgreSQL 14+):

```bash
psql -d postgres -c "CREATE ROLE travel LOGIN PASSWORD 'travel';"   # skip if it exists
psql -d postgres -c "CREATE DATABASE recipe_finder OWNER travel;"

cd backend && ./gradlew bootRun             # API on http://localhost:8095
cd frontend && npm install && npm run dev   # UI on http://localhost:5178
```

No API key is needed: TheMealDB's free test key `1` covers everything this app uses.

### Configuration

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL | local `recipe_finder` |
| `JWT_SECRET` | JWT signing key (≥ 32 chars) | dev-only value |
| `CORS_ALLOWED_ORIGINS` | Allowed UI origins | `http://localhost:5178` |
| `MEALDB_BASE_URL`, `MEALDB_API_KEY` | TheMealDB | public API, key `1` |
| `DEMO_DATA_ENABLED` | Create the demo account on start-up | `true` |

## Tests

```bash
cd backend
./gradlew test    # integration tests use Testcontainers when Docker is available
TEST_DB_URL=jdbc:postgresql://localhost:5432/recipe_finder_test ./gradlew test   # or a local DB
```

The tests never call the real TheMealDB.

## API overview (full docs at `/swagger-ui.html`)

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | Get a JWT |
| GET/PATCH | `/api/auth/me` | Profile, "assume staples" setting |
| GET/POST/DELETE | `/api/pantry`, `/api/pantry/{id}` | Kitchen ingredients (comma-separated add) |
| GET | `/api/ingredients?q=` | Ingredient suggestions |
| GET | `/api/recipes/search?mode=PANTRY\|NAME\|CATEGORY\|AREA&q=&maxMinutes=&maxMissing=&category=&area=` | Ranked results with have/missing per recipe and any warnings |
| GET | `/api/recipes/{ref}` | Recipe (`mealdb:52772` or `mine:7`) with have/missing and substitutes |
| GET | `/api/recipes/meta` | Categories and cuisines |
| GET/DELETE | `/api/recipes/recent`, `/api/recipes/recent/{ref}` | Recently viewed |
| GET/PUT/DELETE | `/api/favourites`, `/api/favourites/{ref}` | Favourites |
| GET | `/api/substitutes?ingredient=` | Substitutes for an ingredient |
| GET/POST/PUT/DELETE | `/api/my-recipes`, `/api/my-recipes/{id}` | Your own recipes |
| GET/POST | `/api/shopping`, `/api/shopping/from-recipe` | List / add one item / add a recipe's missing ingredients |
| PATCH/DELETE | `/api/shopping/{id}`, `/api/shopping/checked` | Tick / remove / clear bought |
| POST | `/api/shopping/checked-to-pantry` | Move bought items to the kitchen |

## Deploying for free

The steps are the same as for [Smart Travel Planner](https://github.com/re15/smart-travel-planner#deploy-for-free): a Neon PostgreSQL database, plus Render using [`render.yaml`](render.yaml). The cache lives in memory, so the first searches after the free instance wakes up are slower.

## Possible next steps

- A weekly meal planner that builds one shopping list for the week
- Nutrition per serving from a free nutrition API (e.g. Open Food Facts)
- Scaling ingredient amounts by number of servings
- "Use it up" mode that favours recipes with ingredients close to their expiry date

Recipes and photos are from [TheMealDB](https://www.themealdb.com), a free, crowd-sourced recipe database. The demo user and own recipes are made up.
