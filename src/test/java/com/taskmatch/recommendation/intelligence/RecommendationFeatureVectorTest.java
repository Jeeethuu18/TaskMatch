package com.taskmatch.recommendation.intelligence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RecommendationFeatureVector Tests")
class RecommendationFeatureVectorTest {

    @Test
    @DisplayName("Should successfully construct feature vector from lists")
    void testValidConstructionFromLists() {
        List<String> names = List.of("skillMatch", "experienceYears", "capacityScore");
        List<Double> values = List.of(0.85, 0.60, 1.0);

        RecommendationFeatureVector vector = new RecommendationFeatureVector(names, values);

        assertEquals(3, vector.size());
        assertEquals(3, vector.getDimension());
        assertEquals(names, vector.getFeatureNames());
        assertEquals(values, vector.getFeatureValues());
        assertEquals(0.85, vector.getValue(0));
        assertEquals(0.60, vector.getValue("experienceYears"));
        assertTrue(vector.containsFeature("capacityScore"));
        assertFalse(vector.containsFeature("nonExistent"));
    }

    @Test
    @DisplayName("Should successfully construct feature vector from map")
    void testValidConstructionFromMap() {
        Map<String, Double> map = new LinkedHashMap<>();
        map.put("f1", 0.1);
        map.put("f2", 0.9);

        RecommendationFeatureVector vector = RecommendationFeatureVector.of(map);

        assertEquals(2, vector.size());
        assertEquals(0.1, vector.getValue("f1"));
        assertEquals(0.9, vector.getValue("f2"));
        assertEquals(map, vector.asMap());
    }

    @Test
    @DisplayName("Should successfully construct feature vector from array")
    void testValidConstructionFromArray() {
        List<String> names = List.of("f1", "f2");
        double[] values = new double[]{0.25, 0.75};

        RecommendationFeatureVector vector = RecommendationFeatureVector.of(names, values);

        assertEquals(2, vector.size());
        assertArrayEquals(new double[]{0.25, 0.75}, vector.getValues());
    }

    @Test
    @DisplayName("Should defensively copy input lists and arrays")
    void testDefensiveCopying() {
        List<String> names = new ArrayList<>(List.of("f1", "f2"));
        List<Double> values = new ArrayList<>(List.of(0.1, 0.2));

        RecommendationFeatureVector vector = new RecommendationFeatureVector(names, values);

        names.add("f3");
        values.add(0.3);

        assertEquals(2, vector.size());
        assertEquals(List.of("f1", "f2"), vector.getFeatureNames());

        double[] valuesArray = vector.getValues();
        valuesArray[0] = 999.0;
        assertEquals(0.1, vector.getValue(0));
    }

    @Test
    @DisplayName("Should reject mismatched dimensions between names and values")
    void testMismatchedDimensionsThrows() {
        List<String> names = List.of("f1", "f2", "f3");
        List<Double> values = List.of(1.0, 2.0);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(names, values));
        assertTrue(ex.getMessage().contains("does not match values size"));
    }

    @Test
    @DisplayName("Should reject empty feature vector")
    void testEmptyFeaturesThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(List.of(), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> RecommendationFeatureVector.of(Map.of()));
    }

    @Test
    @DisplayName("Should reject null or blank feature names")
    void testNullOrBlankNamesThrow() {
        List<String> namesWithNull = new ArrayList<>();
        namesWithNull.add("f1");
        namesWithNull.add(null);
        List<Double> values = List.of(1.0, 2.0);

        assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(namesWithNull, values));

        List<String> namesWithBlank = List.of("f1", "   ");
        assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(namesWithBlank, values));
    }

    @Test
    @DisplayName("Should reject duplicate feature names")
    void testDuplicateNamesThrow() {
        List<String> names = List.of("f1", "f1");
        List<Double> values = List.of(1.0, 2.0);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(names, values));
        assertTrue(ex.getMessage().contains("Duplicate feature name"));
    }

    @Test
    @DisplayName("Should reject null, NaN, and Infinite values")
    void testInvalidValuesThrow() {
        List<String> names = List.of("f1", "f2");

        List<Double> withNull = new ArrayList<>();
        withNull.add(1.0);
        withNull.add(null);
        assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(names, withNull));

        List<Double> withNaN = List.of(1.0, Double.NaN);
        assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(names, withNaN));

        List<Double> withInfinity = List.of(Double.POSITIVE_INFINITY, 2.0);
        assertThrows(IllegalArgumentException.class,
                () -> new RecommendationFeatureVector(names, withInfinity));
    }

    @Test
    @DisplayName("Should support equality, hashCode, and toString")
    void testEqualityHashCodeAndToString() {
        RecommendationFeatureVector v1 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.5, 0.8));
        RecommendationFeatureVector v2 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.5, 0.8));
        RecommendationFeatureVector v3 = RecommendationFeatureVector.of(
                List.of("f1", "f2"), List.of(0.5, 0.9));

        assertEquals(v1, v2);
        assertEquals(v1.hashCode(), v2.hashCode());
        assertNotEquals(v1, v3);
        assertNotNull(v1.toString());
        assertTrue(v1.toString().contains("features"));
    }

    @Test
    @DisplayName("Should correctly find values with OptionalDouble and throw for invalid index")
    void testFindValueAndOutOfBounds() {
        RecommendationFeatureVector vector = RecommendationFeatureVector.of(
                List.of("score"), List.of(0.75));

        assertTrue(vector.findValue("score").isPresent());
        assertEquals(0.75, vector.findValue("score").getAsDouble());
        assertTrue(vector.findValue("unknown").isEmpty());
        assertTrue(vector.findValue(null).isEmpty());

        assertThrows(IndexOutOfBoundsException.class, () -> vector.getValue(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> vector.getValue(5));
        assertThrows(IllegalArgumentException.class, () -> vector.getValue("unknown"));
        assertThrows(IllegalArgumentException.class, () -> vector.getValue(null));
    }
}
