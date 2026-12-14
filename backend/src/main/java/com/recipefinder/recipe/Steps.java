package com.recipefinder.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Splits free-text instructions into numbered steps, dropping "STEP 1" style labels. */
public final class Steps {

    private Steps() {
    }

    private static final Pattern LABEL = Pattern.compile("^(?i)(step\\s*\\d+[.:)]?|\\d+[.)])\\s*");

    public static List<String> split(String instructions) {
        List<String> steps = new ArrayList<>();
        if (instructions == null) {
            return steps;
        }
        for (String line : instructions.split("\\r?\\n")) {
            String s = LABEL.matcher(line.trim()).replaceFirst("").trim();
            if (s.isEmpty() || s.matches("(?i)step\\s*\\d+")) {
                continue;
            }
            steps.add(s);
        }
        // One long paragraph: split into sentences grouped in pairs so steps stay readable.
        if (steps.size() == 1 && steps.get(0).length() > 400) {
            String[] sentences = steps.get(0).split("(?<=[.!?])\\s+(?=[A-Z])");
            steps.clear();
            for (int i = 0; i < sentences.length; i += 2) {
                steps.add(i + 1 < sentences.length ? sentences[i] + " " + sentences[i + 1] : sentences[i]);
            }
        }
        return steps;
    }
}
