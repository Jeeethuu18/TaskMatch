package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FeatureNormalizer Tests")
class FeatureNormalizerTest {

    @Test
    @DisplayName("Should normalize value correctly in standard range")
    void testNormalRangeScaling() {
        assertEquals(0.5, FeatureNormalizer.normalize(5.0, 0.0, 10.0), 1e-6);
        assertEquals(0.25, FeatureNormalizer.normalize(2.5, 0.0, 10.0), 1e-6);
        assertEquals(0.75, FeatureNormalizer.normalize(7.5, 0.0, 10.0), 1e-6);
    }

    @Test
    @DisplayName("Should clamp values at min and max boundaries")
    void testMinMaxBoundaries() {
        assertEquals(0.0, FeatureNormalizer.normalize(0.0, 0.0, 10.0), 1e-6);
        assertEquals(1.0, FeatureNormalizer.normalize(10.0, 0.0, 10.0), 1e-6);

        // Clamping outside bounds
        assertEquals(0.0, FeatureNormalizer.normalize(-5.0, 0.0, 10.0), 1e-6);
        assertEquals(1.0, FeatureNormalizer.normalize(15.0, 0.0, 10.0), 1e-6);
    }

    @Test
    @DisplayName("Should handle min == max deterministically")
    void testMinEqualsMaxDeterministicHandling() {
        // When min == max == 5.0
        // value >= max -> 1.0
        assertEquals(1.0, FeatureNormalizer.normalize(5.0, 5.0, 5.0), 1e-6);
        assertEquals(1.0, FeatureNormalizer.normalize(6.0, 5.0, 5.0), 1e-6);
        // value < min -> 0.0
        assertEquals(0.0, FeatureNormalizer.normalize(4.0, 5.0, 5.0), 1e-6);
    }

    @Test
    @DisplayName("Should reject invalid ranges where min > max")
    void testInvalidRangeThrows() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(5.0, 10.0, 0.0));
        assertTrue(ex.getMessage().contains("min cannot be greater than max"));
    }

    @Test
    @DisplayName("Should reject NaN and infinite inputs")
    void testNaNAndInfiniteInputsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(Double.NaN, 0.0, 10.0));
        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(5.0, Double.NaN, 10.0));
        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(5.0, 0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(Double.POSITIVE_INFINITY, 0.0, 10.0));
        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(5.0, Double.NEGATIVE_INFINITY, 10.0));
    }

    @Test
    @DisplayName("Should validate NormalizationBounds record")
    void testNormalizationBoundsRecord() {
        NormalizationBounds bounds = NormalizationBounds.of(0.0, 100.0);
        assertEquals(0.0, bounds.min());
        assertEquals(100.0, bounds.max());

        assertEquals(0.5, FeatureNormalizer.normalize(50.0, bounds), 1e-6);

        assertThrows(IllegalArgumentException.class, () -> NormalizationBounds.of(100.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> NormalizationBounds.of(Double.NaN, 10.0));
        assertThrows(IllegalArgumentException.class, () -> FeatureNormalizer.normalize(5.0, (NormalizationBounds) null));
    }

    @Test
    @DisplayName("Should normalize entire vector with bounds map")
    void testVectorNormalizationWithBoundsMap() {
        RecommendationFeatureVector rawVector = RecommendationFeatureVector.of(
                List.of("experience", "rating"),
                List.of(5.0, 4.0)
        );

        Map<String, NormalizationBounds> boundsMap = Map.of(
                "experience", NormalizationBounds.of(0.0, 10.0),
                "rating", NormalizationBounds.of(1.0, 5.0)
        );

        RecommendationFeatureVector normalized = FeatureNormalizer.normalize(rawVector, boundsMap);

        assertEquals(0.5, normalized.getValue("experience"), 1e-6); // 5/10
        assertEquals(0.75, normalized.getValue("rating"), 1e-6);     // (4-1)/(5-1) = 3/4 = 0.75
    }

    @Test
    @DisplayName("Should reject vector normalization when bounds are missing")
    void testVectorNormalizationMissingBoundsThrows() {
        RecommendationFeatureVector rawVector = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(1.0, 2.0));
        Map<String, NormalizationBounds> partialMap = Map.of(
                "f1", NormalizationBounds.of(0.0, 10.0));

        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(rawVector, partialMap));
        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(null, partialMap));
        assertThrows(IllegalArgumentException.class,
                () -> FeatureNormalizer.normalize(rawVector, null));
    }
}
