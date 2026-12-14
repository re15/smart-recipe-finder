package com.recipefinder.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipefinder.PostgresTestBase;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@AutoConfigureMockMvc
class RecipeFinderIntegrationTest extends PostgresTestBase {

    private static final FakeMealDb MEALDB;

    static {
        try {
            MEALDB = new FakeMealDb();
        } catch (java.io.IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void mealdb(DynamicPropertyRegistry registry) {
        registry.add("app.mealdb.base-url", MEALDB::baseUrl);
        registry.add("app.mealdb.api-key", () -> "1");
    }

    @AfterAll
    static void stop() {
        MEALDB.stop();
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired CacheManager caches;

    @BeforeEach
    void reset() {
        MEALDB.down = false;
        MEALDB.calls.clear();
        caches.getCacheNames().forEach(n -> caches.getCache(n).clear());
    }

    private String register() throws Exception {
        String email = "u" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        return body(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", "password123", "displayName", "Cook")))))
                .get("token").asText();
    }

    private ResultActions call(String token, MockHttpServletRequestBuilder request, Object payload) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (payload != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(payload));
        }
        return mvc.perform(request);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private void stock(String token, String items) throws Exception {
        call(token, post("/api/pantry"), Map.of("names", items)).andExpect(status().isOk());
    }

    private String myRecipe(String token, String title, List<Map<String, String>> ingredients) throws Exception {
        return body(call(token, post("/api/my-recipes"), Map.of("title", title, "instructions", "Cook for 10 minutes.",
                "ingredients", ingredients)).andExpect(status().isCreated())).get("ref").asText();
    }

    @Test
    void pantrySearchRanksRecipesByWhatIsMissing() throws Exception {
        String token = register();
        stock(token, "Chicken, garlic, Rice, lemon");
        myRecipe(token, "My garlic noodles", List.of(Map.of("name", "Garlic"), Map.of("name", "Egg noodles")));

        JsonNode result = body(call(token, get("/api/recipes/search"), null).andExpect(status().isOk()));
        assertThat(result.get("warnings")).isEmpty();
        List<String> refs = result.get("recipes").findValuesAsText("ref");
        assertThat(refs.get(0)).isEqualTo("mealdb:1001"); // everything in stock (salt is a staple)
        assertThat(result.at("/recipes/0/missing")).isEmpty();
        assertThat(refs).contains("mealdb:1002", "mealdb:1004", "mine:" + refs.stream()
                .filter(r -> r.startsWith("mine:")).findFirst().orElseThrow().substring(5));
        JsonNode soup = result.get("recipes").findParents("ref").stream()
                .filter(n -> n.get("ref").asText().equals("mealdb:1002")).findFirst().orElseThrow();
        assertThat(soup.get("missing").findValuesAsText("")).isEmpty();
        assertThat(json.convertValue(soup.get("missing"), List.class)).containsExactly("Chicken Stock", "Carrots", "Onion");

        // "chicken" fans out to the related TheMealDB names, but not to "Chicken Stock"
        assertThat(MEALDB.count("filter.php?i=chicken_breast")).isEqualTo(1);
        assertThat(MEALDB.count("filter.php?i=chicken_stock")).isZero();
    }

    @Test
    void repeatedSearchesAreServedFromTheCache() throws Exception {
        String token = register();
        stock(token, "Chicken, garlic");
        call(token, get("/api/recipes/search"), null).andExpect(status().isOk());
        int afterFirst = MEALDB.total();
        call(token, get("/api/recipes/search"), null).andExpect(status().isOk());
        call(token, get("/api/recipes/mealdb:1001"), null).andExpect(status().isOk());
        assertThat(MEALDB.total()).isEqualTo(afterFirst);
    }

    @Test
    void filtersByTimeAndMissingCount() throws Exception {
        String token = register();
        stock(token, "Chicken, garlic, rice, lemon");
        JsonNode quick = body(call(token, get("/api/recipes/search?maxMinutes=35"), null));
        quick.get("recipes").forEach(r -> assertThat(r.get("minutes").asInt()).isLessThanOrEqualTo(35));
        JsonNode complete = body(call(token, get("/api/recipes/search?maxMissing=0"), null));
        assertThat(complete.get("recipes").findValuesAsText("ref")).containsExactly("mealdb:1001");
    }

    @Test
    void whenTheRecipeServiceIsDownFavouritesAndOwnRecipesStillWork() throws Exception {
        String token = register();
        stock(token, "Chicken, garlic");
        call(token, put("/api/favourites/mealdb:1001"), null).andExpect(status().isNoContent());
        String mine = myRecipe(token, "Garlic toast", List.of(Map.of("name", "Garlic"), Map.of("name", "Bread")));

        MEALDB.down = true;
        caches.getCacheNames().forEach(n -> caches.getCache(n).clear());

        JsonNode result = body(call(token, get("/api/recipes/search"), null).andExpect(status().isOk()));
        assertThat(result.get("warnings").get(0).asText()).contains("unavailable");
        assertThat(result.get("recipes").findValuesAsText("ref")).contains("mealdb:1001", mine);

        call(token, get("/api/recipes/mealdb:1001"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.fromSavedCopy").value(true))
                .andExpect(jsonPath("$.recipe.title").value("Lemon garlic chicken"));
        call(token, get("/api/recipes/mealdb:1003"), null).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("recipe service")));
        call(token, get("/api/favourites"), null).andExpect(jsonPath("$[0].ref").value("mealdb:1001"));
    }

    @Test
    void recipeDetailShowsMissingIngredientsWithSubstitutesAndIsRemembered() throws Exception {
        String token = register();
        stock(token, "rice, garlic");
        call(token, get("/api/recipes/mealdb:1004"), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.missingCount").value(1))
                .andExpect(jsonPath("$.ingredients[2].name").value("Butter"))
                .andExpect(jsonPath("$.ingredients[2].have").value(false))
                .andExpect(jsonPath("$.ingredients[2].substitutes[0].use").value("olive oil"));
        call(token, get("/api/recipes/mealdb:1002"), null).andExpect(status().isOk());
        call(token, get("/api/recipes/recent"), null)
                .andExpect(jsonPath("$[0].ref").value("mealdb:1002"))
                .andExpect(jsonPath("$[1].ref").value("mealdb:1004"));
    }

    @Test
    void shoppingListMergesIngredientsAndMovesBoughtItemsToThePantry() throws Exception {
        String token = register();
        stock(token, "chicken, garlic");
        String mine = myRecipe(token, "Onion bhaji", List.of(Map.of("name", "Onions", "measure", "2"), Map.of("name", "Gram flour")));

        call(token, post("/api/shopping/from-recipe"), Map.of("ref", "mealdb:1002")).andExpect(status().isOk());
        JsonNode list = body(call(token, post("/api/shopping/from-recipe"), Map.of("ref", mine)).andExpect(status().isOk()));
        JsonNode onion = list.findParents("name").stream().filter(n -> n.get("name").asText().startsWith("Onion")).findFirst().orElseThrow();
        assertThat(onion.get("measures").asText()).isEqualTo("1 + 2");
        assertThat(onion.get("forRecipes").asText()).isEqualTo("Chicken soup, Onion bhaji");
        assertThat(onion.get("aisle").asText()).isEqualTo("Produce");
        assertThat(list.findValuesAsText("name")).doesNotContain("Chicken", "Garlic");

        call(token, patch("/api/shopping/" + onion.get("id").asLong()), Map.of("checked", true)).andExpect(status().isOk());
        call(token, post("/api/shopping/checked-to-pantry"), null).andExpect(jsonPath("$.moved").value(1));
        assertThat(body(call(token, get("/api/pantry"), null)).findValuesAsText("normalized")).contains("onion");
        assertThat(body(call(token, get("/api/shopping"), null)).findValuesAsText("name")).doesNotContain("Onion");
        stock(token, "lemon");
        call(token, post("/api/shopping/from-recipe"), Map.of("ref", "mealdb:1001"))
                .andExpect(status().isBadRequest()); // nothing missing any more
    }

    @Test
    void usersOnlySeeTheirOwnDataAndInputIsValidated() throws Exception {
        String alice = register();
        String bob = register();
        String mine = myRecipe(alice, "Secret sauce", List.of(Map.of("name", "Tomato")));
        call(alice, put("/api/favourites/" + mine), null).andExpect(status().isNoContent());

        call(bob, get("/api/recipes/" + mine), null).andExpect(status().isNotFound());
        call(bob, put("/api/favourites/" + mine), null).andExpect(status().isNotFound());
        call(bob, get("/api/recipes/search"), null).andExpect(status().isBadRequest()); // empty pantry
        call(bob, get("/api/recipes/not-a-ref"), null).andExpect(status().isBadRequest());
        call(bob, get("/api/recipes/search?maxMinutes=1"), null).andExpect(status().isBadRequest());
        call(bob, post("/api/my-recipes"), Map.of("title", "No ingredients", "ingredients", List.of()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.ingredients").exists());
        mvc.perform(get("/api/pantry")).andExpect(status().isUnauthorized());

        // Deleting your recipe also removes it from favourites.
        call(alice, delete("/api/my-recipes/" + mine.substring(5)), null).andExpect(status().isNoContent());
        call(alice, get("/api/favourites"), null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void browseByCategoryAndSearchByName() throws Exception {
        String token = register();
        stock(token, "garlic");
        assertThat(body(call(token, get("/api/recipes/search?mode=CATEGORY&q=Chicken"), null)).get("recipes").findValuesAsText("ref"))
                .containsExactlyInAnyOrder("mealdb:1001", "mealdb:1002", "mealdb:1003");
        assertThat(body(call(token, get("/api/recipes/search?mode=NAME&q=soup"), null)).get("recipes").findValuesAsText("title"))
                .containsExactly("Chicken soup");
        call(token, get("/api/ingredients?q=chi"), null).andExpect(jsonPath("$[0]").value("Chicken"));
    }
}
