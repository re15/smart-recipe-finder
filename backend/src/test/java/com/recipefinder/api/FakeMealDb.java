package com.recipefinder.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** A small TheMealDB with four recipes. Counts requests per endpoint and can be switched "down". */
final class FakeMealDb {

    final Map<String, AtomicInteger> calls = new ConcurrentHashMap<>();
    volatile boolean down;
    private final HttpServer server;

    static final Map<String, List<String>> BY_INGREDIENT = Map.of(
            "chicken", List.of("1001", "1002"),
            "chicken_breast", List.of("1001", "1003"),
            "garlic", List.of("1001", "1002", "1004"),
            "rice", List.of("1004"),
            "lemon", List.of("1001"));

    static final Map<String, String> MEALS = Map.of(
            "1001", meal("1001", "Lemon garlic chicken", "Chicken", "Greek", "Bake for 30 minutes.",
                    "Chicken Breast", "2", "Garlic", "3 cloves", "Salt", "1 tsp", "Lemon Juice", "2 tbsp"),
            "1002", meal("1002", "Chicken soup", "Chicken", "British", "Simmer for 40 minutes.",
                    "Chicken", "500g", "Garlic", "2 cloves", "Chicken Stock", "1 litre", "Carrots", "2", "Onion", "1"),
            "1003", meal("1003", "Chicken salad", "Chicken", "American", "Toss together.",
                    "Chicken Breast", "1", "Lettuce", "1 head", "Mayonnaise", "3 tbsp", "Celery", "2 sticks"),
            "1004", meal("1004", "Garlic butter rice", "Side", "Indian", "Cook the rice for 15 minutes.",
                    "Rice", "300g", "Garlic", "4 cloves", "Butter", "2 tbsp"));

    FakeMealDb() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/api/json/v1";
    }

    int count(String endpointAndParam) {
        AtomicInteger n = calls.get(endpointAndParam);
        return n == null ? 0 : n.get();
    }

    int total() {
        return calls.values().stream().mapToInt(AtomicInteger::get).sum();
    }

    void stop() {
        server.stop(0);
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String endpoint = path.substring(path.lastIndexOf('/') + 1);
        String query = ex.getRequestURI().getRawQuery();
        String key = query.substring(0, query.indexOf('='));
        String value = URLDecoder.decode(query.substring(query.indexOf('=') + 1), StandardCharsets.UTF_8);
        calls.computeIfAbsent(endpoint + "?" + key + "=" + value, k -> new AtomicInteger()).incrementAndGet();
        if (!path.startsWith("/api/json/v1/1/")) {
            reply(ex, 404, "{}");
            return;
        }
        if (down) {
            reply(ex, 503, "<html>Service Unavailable</html>");
            return;
        }
        String body = switch (endpoint + "?" + key) {
            case "list.php?i" -> "{\"meals\":[" + String.join(",", List.of("Chicken", "Chicken Breast", "Chicken Stock",
                    "Garlic", "Rice", "Lemon").stream().map(n -> "{\"strIngredient\":\"" + n + "\"}").toList()) + "]}";
            case "list.php?c" -> "{\"meals\":[{\"strCategory\":\"Chicken\"},{\"strCategory\":\"Side\"}]}";
            case "list.php?a" -> "{\"meals\":[{\"strArea\":\"Greek\"},{\"strArea\":\"Indian\"}]}";
            case "filter.php?i" -> stubs(BY_INGREDIENT.getOrDefault(value, List.of()));
            case "filter.php?c" -> stubs(MEALS.keySet().stream().filter(id -> MEALS.get(id).contains("\"strCategory\":\"" + value + "\"")).sorted().toList());
            case "lookup.php?i" -> MEALS.containsKey(value) ? "{\"meals\":[" + MEALS.get(value) + "]}" : "{\"meals\":null}";
            case "search.php?s" -> "{\"meals\":[" + String.join(",", MEALS.values().stream()
                    .filter(m -> m.toLowerCase().contains("\"strmeal\":\"") && m.toLowerCase().contains(value.toLowerCase())).toList()) + "]}";
            default -> "{\"meals\":null}";
        };
        reply(ex, 200, body.equals("{\"meals\":[]}") ? "{\"meals\":null}" : body);
    }

    private static String stubs(List<String> ids) {
        if (ids.isEmpty()) {
            return "{\"meals\":null}";
        }
        return "{\"meals\":[" + String.join(",", ids.stream().map(id -> "{\"idMeal\":\"" + id + "\",\"strMeal\":\"Meal " + id
                + "\",\"strMealThumb\":\"https://img.test/" + id + ".jpg\"}").toList()) + "]}";
    }

    private static String meal(String id, String title, String category, String area, String instructions, String... pairs) {
        StringBuilder sb = new StringBuilder("{\"idMeal\":\"" + id + "\",\"strMeal\":\"" + title + "\",\"strCategory\":\""
                + category + "\",\"strArea\":\"" + area + "\",\"strInstructions\":\"" + instructions
                + "\",\"strMealThumb\":\"https://img.test/" + id + ".jpg\"");
        for (int i = 0; i < pairs.length / 2; i++) {
            sb.append(",\"strIngredient").append(i + 1).append("\":\"").append(pairs[2 * i]).append("\",\"strMeasure")
                    .append(i + 1).append("\":\"").append(pairs[2 * i + 1]).append('"');
        }
        return sb.append(",\"strIngredient20\":\"\",\"strMeasure20\":null}").toString();
    }

    private static void reply(HttpExchange ex, int status, String body) throws IOException {
        byte[] out = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, out.length);
        ex.getResponseBody().write(out);
        ex.close();
    }
}
