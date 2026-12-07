package com.taskmatch.recommendation.intelligence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Immutable representation of a numeric feature vector used for recommendation intelligence.
 * Maintains an ordered sequence of named numeric features.
 */
public final class RecommendationFeatureVector {

    private final List<String> featureNames;
    private final double[] values;
    private final Map<String, Double> featureMap;

    public RecommendationFeatureVector(List<String> names, List<Double> valuesList) {
        if (names == null) {
            throw new IllegalArgumentException("Feature names list cannot be null");
        }
        if (valuesList == null) {
            throw new IllegalArgumentException("Feature values list cannot be null");
        }
        if (names.size() != valuesList.size()) {
            throw new IllegalArgumentException("Feature names size (" + names.size() +
                    ") does not match values size (" + valuesList.size() + ")");
        }
        if (names.isEmpty()) {
            throw new IllegalArgumentException("Feature vector must have at least one feature");
        }

        List<String> validatedNames = new ArrayList<>(names.size());
        double[] validatedValues = new double[valuesList.size()];
        Map<String, Double> map = new LinkedHashMap<>();

        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (name == null) {
                throw new IllegalArgumentException("Feature name cannot be null at index " + i);
            }
            String trimmed = name.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("Feature name cannot be blank at index " + i);
            }
            if (map.containsKey(trimmed)) {
                throw new IllegalArgumentException("Duplicate feature name: " + trimmed);
            }

            Double val = valuesList.get(i);
            if (val == null) {
                throw new IllegalArgumentException("Feature value cannot be null for feature: " + trimmed);
            }
            if (Double.isNaN(val) || Double.isInfinite(val)) {
                throw new IllegalArgumentException("Feature value cannot be NaN or infinite for feature: " + trimmed);
            }

            validatedNames.add(trimmed);
            validatedValues[i] = val;
            map.put(trimmed, val);
        }

        this.featureNames = Collections.unmodifiableList(validatedNames);
        this.values = validatedValues;
        this.featureMap = Collections.unmodifiableMap(map);
    }

    public RecommendationFeatureVector(List<String> names, double[] valuesArray) {
        if (names == null) {
            throw new IllegalArgumentException("Feature names list cannot be null");
        }
        if (valuesArray == null) {
            throw new IllegalArgumentException("Feature values array cannot be null");
        }
        if (names.size() != valuesArray.length) {
            throw new IllegalArgumentException("Feature names size (" + names.size() +
                    ") does not match values length (" + valuesArray.length + ")");
        }
        if (names.isEmpty()) {
            throw new IllegalArgumentException("Feature vector must have at least one feature");
        }

        List<String> validatedNames = new ArrayList<>(names.size());
        double[] validatedValues = new double[valuesArray.length];
        Map<String, Double> map = new LinkedHashMap<>();

        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            if (name == null) {
                throw new IllegalArgumentException("Feature name cannot be null at index " + i);
            }
            String trimmed = name.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("Feature name cannot be blank at index " + i);
            }
            if (map.containsKey(trimmed)) {
                throw new IllegalArgumentException("Duplicate feature name: " + trimmed);
            }

            double val = valuesArray[i];
            if (Double.isNaN(val) || Double.isInfinite(val)) {
                throw new IllegalArgumentException("Feature value cannot be NaN or infinite for feature: " + trimmed);
            }

            validatedNames.add(trimmed);
            validatedValues[i] = val;
            map.put(trimmed, val);
        }

        this.featureNames = Collections.unmodifiableList(validatedNames);
        this.values = validatedValues;
        this.featureMap = Collections.unmodifiableMap(map);
    }

    public static RecommendationFeatureVector of(Map<String, Double> features) {
        if (features == null) {
            throw new IllegalArgumentException("Features map cannot be null");
        }
        if (features.isEmpty()) {
            throw new IllegalArgumentException("Feature vector must have at least one feature");
        }
        List<String> names = new ArrayList<>(features.keySet());
        List<Double> values = new ArrayList<>(features.values());
        return new RecommendationFeatureVector(names, values);
    }

    public static RecommendationFeatureVector of(List<String> names, List<Double> values) {
        return new RecommendationFeatureVector(names, values);
    }

    public static RecommendationFeatureVector of(List<String> names, double[] values) {
        return new RecommendationFeatureVector(names, values);
    }

    public int size() {
        return values.length;
    }

    public int getDimension() {
        return values.length;
    }

    public List<String> getFeatureNames() {
        return featureNames;
    }

    public List<Double> getFeatureValues() {
        List<Double> list = new ArrayList<>(values.length);
        for (double v : values) {
            list.add(v);
        }
        return Collections.unmodifiableList(list);
    }

    public double[] getValues() {
        return values.clone();
    }

    public double getValue(int index) {
        if (index < 0 || index >= values.length) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + values.length);
        }
        return values[index];
    }

    public double getValue(String featureName) {
        if (featureName == null) {
            throw new IllegalArgumentException("Feature name cannot be null");
        }
        Double val = featureMap.get(featureName.trim());
        if (val == null) {
            throw new IllegalArgumentException("Feature not found: " + featureName);
        }
        return val;
    }

    public OptionalDouble findValue(String featureName) {
        if (featureName == null) {
            return OptionalDouble.empty();
        }
        Double val = featureMap.get(featureName.trim());
        return val != null ? OptionalDouble.of(val) : OptionalDouble.empty();
    }

    public boolean containsFeature(String featureName) {
        if (featureName == null) {
            return false;
        }
        return featureMap.containsKey(featureName.trim());
    }

    public Map<String, Double> asMap() {
        return featureMap;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RecommendationFeatureVector that)) return false;
        return featureNames.equals(that.featureNames) && Arrays.equals(values, that.values);
    }

    @Override
    public int hashCode() {
        return Objects.hash(featureNames, Arrays.hashCode(values));
    }

    @Override
    public String toString() {
        return "RecommendationFeatureVector{features=" + featureMap + "}";
    }
}
