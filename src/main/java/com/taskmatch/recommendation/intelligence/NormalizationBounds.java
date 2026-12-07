package com.taskmatch.recommendation.intelligence;

/**
 * Immutable bounds [min, max] used for feature normalization.
 */
public record NormalizationBounds(double min, double max) {

    public NormalizationBounds {
        if (Double.isNaN(min) || Double.isInfinite(min)) {
            throw new IllegalArgumentException("min must be a finite number: " + min);
        }
        if (Double.isNaN(max) || Double.isInfinite(max)) {
            throw new IllegalArgumentException("max must be a finite number: " + max);
        }
        if (min > max) {
            throw new IllegalArgumentException("min cannot be greater than max: " + min + " > " + max);
        }
    }

    public static NormalizationBounds of(double min, double max) {
        return new NormalizationBounds(min, max);
    }
}
