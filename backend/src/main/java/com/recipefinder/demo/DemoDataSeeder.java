package com.recipefinder.demo;

import com.recipefinder.auth.User;
import com.recipefinder.auth.UserRepository;
import com.recipefinder.common.ExternalServiceException;
import com.recipefinder.favourite.FavouriteStore;
import com.recipefinder.history.RecentlyViewed;
import com.recipefinder.mealdb.MealDbCatalog;
import com.recipefinder.myrecipe.MyRecipeService;
import com.recipefinder.myrecipe.MyRecipeService.IngredientLine;
import com.recipefinder.myrecipe.MyRecipeService.MyRecipeRequest;
import com.recipefinder.pantry.PantryService;
import com.recipefinder.shopping.ShoppingService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * A demo account with a stocked kitchen, two family recipes, a shopping list and (when TheMealDB
 * is reachable) a few favourites. Rebuilt on every start.
 */
@Component
@ConditionalOnProperty(prefix = "app.demo", name = "enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    public static final String DEMO_EMAIL = "demo@recipefinder.dev";
    public static final String DEMO_PASSWORD = "demo1234";
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    /** Teriyaki Chicken Casserole, Chicken Handi, Spaghetti Bolognese, Pancakes. */
    static final List<String> FAVOURITES = List.of("52772", "52795", "52770", "52854");

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PantryService pantry;
    private final MyRecipeService myRecipes;
    private final ShoppingService shopping;
    private final FavouriteStore favourites;
    private final RecentlyViewed history;
    private final MealDbCatalog catalog;
    private final TransactionTemplate tx;

    public DemoDataSeeder(UserRepository users, PasswordEncoder encoder, PantryService pantry, MyRecipeService myRecipes,
            ShoppingService shopping, FavouriteStore favourites, RecentlyViewed history, MealDbCatalog catalog,
            TransactionTemplate tx) {
        this.users = users;
        this.encoder = encoder;
        this.pantry = pantry;
        this.myRecipes = myRecipes;
        this.shopping = shopping;
        this.favourites = favourites;
        this.history = history;
        this.catalog = catalog;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long userId = tx.execute(s -> {
            users.findByEmailIgnoreCase(DEMO_EMAIL).ifPresent(u -> {
                users.delete(u);
                users.flush();
            });
            User user = users.save(new User(DEMO_EMAIL, encoder.encode(DEMO_PASSWORD), "Alex"));
            Long id = user.getId();
            pantry.add(id, "Chicken, Garlic, Onion, Rice, Tomatoes, Eggs, Butter, Spaghetti, Parmesan, Lemon, "
                    + "Soy sauce, Ginger, Potatoes, Carrots, Milk, Plain flour, Honey, Spinach");
            myRecipes.create(id, new MyRecipeRequest("Grandma's red lentil soup", "Vegetarian", "Turkish",
                    "Fry the onion and carrot in butter for 5 minutes.\nAdd the lentils, cumin and stock and simmer for 25 minutes.\n"
                            + "Blend until smooth, season and finish with lemon juice.",
                    40, 4, null, null, List.of(new IngredientLine("Red lentils", "250g"), new IngredientLine("Onion", "1"),
                    new IngredientLine("Carrots", "2"), new IngredientLine("Butter", "1 tbsp"),
                    new IngredientLine("Cumin", "1 tsp"), new IngredientLine("Vegetable stock", "1.2 litres"),
                    new IngredientLine("Lemon", "½"))));
            myRecipes.create(id, new MyRecipeRequest("Weeknight egg fried rice", "Side", "Chinese",
                    "Scramble the eggs in a hot wok and set aside.\nFry the garlic, ginger and spring onions for 1 minute.\n"
                            + "Add the cold rice and stir-fry for 4 minutes, then the soy sauce, peas and eggs.",
                    null, 2, null, null, List.of(new IngredientLine("Rice", "300g cooked, cold"),
                    new IngredientLine("Eggs", "3"), new IngredientLine("Garlic", "2 cloves"),
                    new IngredientLine("Ginger", "2 cm"), new IngredientLine("Spring onions", "4"),
                    new IngredientLine("Frozen peas", "100g"), new IngredientLine("Soy sauce", "2 tbsp"))));
            shopping.addManual(id, "Red lentils", "250g");
            shopping.addManual(id, "Cumin", "1 jar");
            shopping.addManual(id, "Spring onions", "1 bunch");
            shopping.addManual(id, "Greek yogurt", "500g");
            return id;
        });
        int saved = 0;
        for (String id : FAVOURITES) {
            try {
                var recipe = catalog.recipe(id);
                if (recipe.isPresent()) {
                    favourites.save(userId, recipe.get());
                    history.record(userId, recipe.get());
                    saved++;
                }
            } catch (ExternalServiceException e) {
                log.info("TheMealDB unreachable while seeding favourites; the demo starts without them");
                break;
            }
        }
        log.info("Seeded demo account {} ({} favourites)", DEMO_EMAIL, saved);
    }
}
