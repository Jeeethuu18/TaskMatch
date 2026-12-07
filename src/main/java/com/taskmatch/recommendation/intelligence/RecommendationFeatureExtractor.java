package com.taskmatch.recommendation.intelligence;

/**
 * Functional abstraction for extracting a {@link RecommendationFeatureVector}
 * from a target entity and a subject entity.
 *
 * @param <Target>  the target entity type (e.g. Job, Task)
 * @param <Subject> the subject entity type (e.g. Candidate, Employee)
 */
@FunctionalInterface
public interface RecommendationFeatureExtractor<Target, Subject> {

    /**
     * Extracts a numeric feature vector comparing or representing the subject in the context of the target.
     *
     * @param target  the target entity context
     * @param subject the subject entity being evaluated
     * @return the extracted feature vector
     */
    RecommendationFeatureVector extract(Target target, Subject subject);
}
