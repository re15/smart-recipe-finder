package com.recipefinder.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Cors cors, Demo demo, MealDb mealdb) {

    public record Jwt(String secret, long expiryMinutes) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Demo(boolean enabled) {
    }

    /**
     * TheMealDB. The public test key "1" is free for development and portfolio use; a supporter key
     * only changes the URL.
     */
    public record MealDb(String baseUrl, String apiKey, int timeoutSeconds, int maxConcurrency) {
    }
}
