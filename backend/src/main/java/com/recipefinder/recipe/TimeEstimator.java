package com.recipefinder.recipe;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TheMealDB has no cooking times, so they are estimated: the durations written in the method
 * ("simmer for 20-25 minutes", "bake for 1 hour") are added up (upper bound of ranges), plus
 * preparation time that grows with the number of ingredients. Shown in the UI as an estimate.
 */
public final class TimeEstimator {

    private TimeEstimator() {
    }

    public record Estimate(int minutes, boolean fromInstructions) {
    }

    private static final Pattern DURATION = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?|an?|half an?|one|two|three|four|five|ten|fifteen|twenty|thirty|forty|forty-five)"
                    + "(?:\\s*(?:-|–|to|or)\\s*(\\d+(?:[.,]\\d+)?))?\\s*(hours?|hrs?|minutes?|mins?)\\b");
    private static final Pattern OVERNIGHT = Pattern.compile("\\bovernight\\b");

    public static Estimate estimate(List<String> steps, int ingredientCount) {
        String text = String.join(" ", steps).toLowerCase(Locale.ROOT);
        double total = 0;
        boolean found = false;
        Matcher m = DURATION.matcher(text);
        while (m.find()) {
            double value = m.group(2) != null ? parse(m.group(2)) : parse(m.group(1));
            if (value <= 0) {
                continue;
            }
            total += m.group(3).startsWith("h") ? value * 60 : value;
            found = true;
        }
        if (OVERNIGHT.matcher(text).find()) {
            total += 8 * 60;
            found = true;
        }
        int prep = Math.min(25, 5 + 2 * ingredientCount);
        int minutes = (int) Math.round(total) + prep;
        if (!found) {
            minutes = 15 + 2 * ingredientCount + prep / 2;
        }
        // Round to 5 minutes; anything above 3 hours to the half hour.
        int step = minutes > 180 ? 30 : 5;
        minutes = Math.max(step, (int) Math.round(minutes / (double) step) * step);
        return new Estimate(minutes, found);
    }

    private static double parse(String token) {
        switch (token) {
            case "a": case "an": case "one": return 1;
            case "half a": case "half an": return 0.5;
            case "two": return 2;
            case "three": return 3;
            case "four": return 4;
            case "five": return 5;
            case "ten": return 10;
            case "fifteen": return 15;
            case "twenty": return 20;
            case "thirty": return 30;
            case "forty": return 40;
            case "forty-five": return 45;
            default:
                try {
                    return Double.parseDouble(token.replace(',', '.'));
                } catch (NumberFormatException e) {
                    return 0;
                }
        }
    }
}
