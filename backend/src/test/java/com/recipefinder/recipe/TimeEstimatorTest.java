package com.recipefinder.recipe;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TimeEstimatorTest {

    @Test
    void addsUpDurationsUsingTheUpperBoundOfRanges() {
        var e = TimeEstimator.estimate(List.of("Simmer for 20-25 minutes.", "Bake for 1 hour.", "Rest 5 mins."), 5);
        // 25 + 60 + 5 = 90, plus prep 5 + 2*5 = 15 → 105
        assertThat(e.minutes()).isEqualTo(105);
        assertThat(e.fromInstructions()).isTrue();
    }

    @Test
    void understandsWordsAndOvernight() {
        assertThat(TimeEstimator.estimate(List.of("Cook for half an hour"), 0).minutes()).isEqualTo(35);
        assertThat(TimeEstimator.estimate(List.of("Marinate overnight, then grill for ten minutes."), 4).minutes())
                .isEqualTo(510); // 480 + 10 + 13 → 503, rounded to the half hour above 3 h
    }

    @Test
    void ignoresTemperaturesAndFallsBackWithoutDurations() {
        var e = TimeEstimator.estimate(List.of("Preheat the oven to 180C.", "Mix everything and serve."), 6);
        assertThat(e.fromInstructions()).isFalse();
        assertThat(e.minutes()).isEqualTo(35); // 15 + 12 + 17/2 → 35.5 → 35
    }
}
