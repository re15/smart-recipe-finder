package com.recipefinder.mealdb;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipefinder.common.ExternalServiceException;
import com.recipefinder.config.AppProperties;
import com.recipefinder.recipe.Recipe;
import com.recipefinder.recipe.RecipeRef;
import com.recipefinder.recipe.Steps;
import com.recipefinder.recipe.TimeEstimator;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * HTTP client for TheMealDB (https://www.themealdb.com/api.php). Every call has timeouts, at most
 * {@code maxConcurrency} calls run at once (to stay polite to a free API), server errors and
 * network failures are retried once, and anything else becomes a 503 with a clear message.
 * Caching lives one layer up in {@link MealDbCatalog}.
 */
@Component
public class MealDbClient {

    private static final Logger log = LoggerFactory.getLogger(MealDbClient.class);

    private final RestClient http;
    private final String base;
    private final Semaphore permits;

    public MealDbClient(RestClient.Builder builder, AppProperties properties) {
        AppProperties.MealDb cfg = properties.mealdb();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build());
        factory.setReadTimeout(Duration.ofSeconds(cfg.timeoutSeconds()));
        this.http = builder.requestFactory(factory).defaultHeader("User-Agent", "smart-recipe-finder").build();
        this.base = cfg.baseUrl().replaceAll("/+$", "") + "/" + cfg.apiKey();
        this.permits = new Semaphore(Math.max(1, cfg.maxConcurrency()));
    }

    public List<Recipe.Stub> filterByIngredient(String apiIngredient) {
        return stubs(get("filter.php", "i", apiIngredient));
    }

    public List<Recipe.Stub> filterByCategory(String category) {
        return stubs(get("filter.php", "c", category));
    }

    public List<Recipe.Stub> filterByArea(String area) {
        return stubs(get("filter.php", "a", area));
    }

    public Optional<Recipe> lookup(String id) {
        List<Recipe> found = recipes(get("lookup.php", "i", id));
        return found.stream().findFirst();
    }

    public List<Recipe> searchByName(String query) {
        return recipes(get("search.php", "s", query));
    }

    public List<String> categories() {
        return names(get("list.php", "c", "list"), "strCategory");
    }

    public List<String> areas() {
        return names(get("list.php", "a", "list"), "strArea");
    }

    public List<String> ingredients() {
        return names(get("list.php", "i", "list"), "strIngredient");
    }

    private JsonNode get(String path, String param, String value) {
        URI uri = UriComponentsBuilder.fromUriString(base + "/" + path).queryParam(param, value).encode().build().toUri();
        for (int attempt = 1; ; attempt++) {
            try {
                if (!permits.tryAcquire(10, TimeUnit.SECONDS)) {
                    throw new ExternalServiceException("The recipe service is busy. Please try again.");
                }
                try {
                    JsonNode body = http.get().uri(uri).retrieve().body(JsonNode.class);
                    if (body == null || !body.isObject()) {
                        throw new ExternalServiceException("The recipe service returned an unexpected response");
                    }
                    return body;
                } finally {
                    permits.release();
                }
            } catch (HttpStatusCodeException e) {
                int status = e.getStatusCode().value();
                if (status == 429) {
                    throw new ExternalServiceException("The recipe service is rate limiting requests. Please try again in a minute.");
                }
                if (status >= 500 && attempt == 1) {
                    log.debug("TheMealDB {} on {}, retrying once", status, path);
                    pause();
                    continue;
                }
                log.warn("TheMealDB {} for {}", status, path);
                throw new ExternalServiceException("The recipe service is unavailable right now (" + status + ")");
            } catch (RestClientException e) {
                if (attempt == 1) {
                    pause();
                    continue;
                }
                log.warn("TheMealDB unreachable: {}", e.getMessage());
                throw new ExternalServiceException("The recipe service is unreachable right now");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ExternalServiceException("Interrupted");
            }
        }
    }

    private static void pause() {
        try {
            Thread.sleep(300);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** {"meals": null} means "nothing found", not an error. */
    private static List<Recipe.Stub> stubs(JsonNode body) {
        List<Recipe.Stub> out = new ArrayList<>();
        for (JsonNode m : body.path("meals")) {
            if (m.hasNonNull("idMeal")) {
                out.add(new Recipe.Stub(RecipeRef.mealDb(m.get("idMeal").asText()), m.path("strMeal").asText(),
                        text(m, "strMealThumb")));
            }
        }
        return out;
    }

    /** Names in list order without duplicates (TheMealDB's cuisine list repeats a few). */
    private static List<String> names(JsonNode body, String field) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (JsonNode m : body.path("meals")) {
            String v = text(m, field);
            if (v != null) {
                out.add(v);
            }
        }
        return List.copyOf(out);
    }

    private static List<Recipe> recipes(JsonNode body) {
        List<Recipe> out = new ArrayList<>();
        for (JsonNode m : body.path("meals")) {
            if (m.hasNonNull("idMeal")) {
                out.add(toRecipe(m));
            }
        }
        return out;
    }

    /** strIngredient1..20 / strMeasure1..20 → a list; empty slots are skipped. */
    static Recipe toRecipe(JsonNode m) {
        List<Recipe.Ingredient> ingredients = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            String name = text(m, "strIngredient" + i);
            if (name != null) {
                ingredients.add(new Recipe.Ingredient(name, text(m, "strMeasure" + i)));
            }
        }
        List<String> steps = Steps.split(text(m, "strInstructions"));
        TimeEstimator.Estimate estimate = TimeEstimator.estimate(steps, ingredients.size());
        String tags = text(m, "strTags");
        List<String> tagList = tags == null ? List.of()
                : Arrays.stream(tags.split(",")).map(String::trim).filter(t -> !t.isEmpty()).toList();
        return new Recipe(RecipeRef.mealDb(m.get("idMeal").asText()), Recipe.Source.MEALDB, text(m, "strMeal"),
                text(m, "strCategory"), text(m, "strArea"), text(m, "strMealThumb"), tagList, ingredients, steps,
                text(m, "strYoutube"), text(m, "strSource"), null, estimate.minutes(), true);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        if (v == null || v.isNull()) {
            return null;
        }
        String s = v.asText().trim();
        return s.isEmpty() ? null : s;
    }
}
