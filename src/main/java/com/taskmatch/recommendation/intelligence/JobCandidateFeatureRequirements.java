package com.taskmatch.recommendation.intelligence;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable specification of requirements used during Job-to-Candidate feature extraction.
 * Encapsulates required skills, required proficiency levels, minimum experience,
 * target location, and keyword requirements.
 */
public final class JobCandidateFeatureRequirements {

    private final Map<String, Integer> requiredSkills;
    private final Integer minimumExperience;
    private final String location;
    private final List<String> keywords;
    private final List<String> fallbackKnownSkills;

    public JobCandidateFeatureRequirements(
            Map<String, Integer> requiredSkills,
            Integer minimumExperience,
            String location,
            List<String> keywords,
            List<String> fallbackKnownSkills) {
        Map<String, Integer> normalizedSkills = new LinkedHashMap<>();
        if (requiredSkills != null) {
            for (Map.Entry<String, Integer> entry : requiredSkills.entrySet()) {
                if (entry.getKey() != null) {
                    String normName = normalizeSkillName(entry.getKey());
                    if (!normName.isEmpty()) {
                        int prof = entry.getValue() != null ? Math.max(1, Math.min(5, entry.getValue())) : 1;
                        normalizedSkills.put(normName, prof);
                    }
                }
            }
        }
        this.requiredSkills = Collections.unmodifiableMap(normalizedSkills);
        this.minimumExperience = minimumExperience;
        this.location = location != null && !location.trim().isEmpty() ? location.trim() : null;

        List<String> kwList = new ArrayList<>();
        if (keywords != null) {
            for (String kw : keywords) {
                if (kw != null && !kw.trim().isEmpty()) {
                    kwList.add(kw.trim());
                }
            }
        }
        this.keywords = Collections.unmodifiableList(kwList);

        List<String> skillList = new ArrayList<>();
        if (fallbackKnownSkills != null) {
            for (String s : fallbackKnownSkills) {
                if (s != null && !s.trim().isEmpty()) {
                    skillList.add(s.trim());
                }
            }
        }
        this.fallbackKnownSkills = Collections.unmodifiableList(skillList);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static JobCandidateFeatureRequirements empty() {
        return builder().build();
    }

    public static JobCandidateFeatureRequirements fromAttributes(Map<String, Object> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return empty();
        }
        Builder builder = builder();

        // 1. Required skills
        Object reqSkillsObj = attributes.get("requiredSkills");
        if (reqSkillsObj == null) {
            reqSkillsObj = attributes.get("skills");
        }
        if (reqSkillsObj instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null) {
                    String name = entry.getKey().toString().trim();
                    if (!name.isEmpty()) {
                        int prof = 1;
                        if (entry.getValue() instanceof Number num) {
                            prof = Math.max(1, Math.min(5, num.intValue()));
                        }
                        builder.requiredSkill(name, prof);
                    }
                }
            }
        } else if (reqSkillsObj instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item != null) {
                    parseSkillString(item.toString(), builder);
                }
            }
        } else if (reqSkillsObj instanceof String str && !str.isBlank()) {
            for (String part : str.split(",")) {
                parseSkillString(part, builder);
            }
        }

        // 2. Minimum experience
        Object expObj = attributes.get("minExperience");
        if (expObj == null) {
            expObj = attributes.get("requiredExperience");
        }
        if (expObj instanceof Number num) {
            builder.minimumExperience(Math.max(0, num.intValue()));
        } else if (expObj instanceof String str && !str.isBlank()) {
            try {
                builder.minimumExperience(Math.max(0, Integer.parseInt(str.trim())));
            } catch (NumberFormatException ignored) {
            }
        }

        // 3. Location
        Object locObj = attributes.get("location");
        if (locObj instanceof String str && !str.isBlank()) {
            builder.location(str.trim());
        }

        // 4. Keywords
        Object kwObj = attributes.get("keywords");
        if (kwObj instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item != null && !item.toString().isBlank()) {
                    builder.keyword(item.toString().trim());
                }
            }
        } else if (kwObj instanceof String str && !str.isBlank()) {
            for (String part : str.split(",")) {
                if (!part.trim().isEmpty()) {
                    builder.keyword(part.trim());
                }
            }
        }

        return builder.build();
    }

    private static void parseSkillString(String item, Builder builder) {
        String trimmed = item.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        if (trimmed.contains(":")) {
            String[] parts = trimmed.split(":", 2);
            String name = parts[0].trim();
            int prof = 1;
            try {
                prof = Math.max(1, Math.min(5, Integer.parseInt(parts[1].trim())));
            } catch (NumberFormatException ignored) {
            }
            if (!name.isEmpty()) {
                builder.requiredSkill(name, prof);
            }
        } else {
            builder.requiredSkill(trimmed, 1);
        }
    }

    public Map<String, Integer> getRequiredSkills() {
        return requiredSkills;
    }

    public Integer getMinimumExperience() {
        return minimumExperience;
    }

    public String getLocation() {
        return location;
    }

    public List<String> getKeywords() {
        return keywords;
    }

    public List<String> getFallbackKnownSkills() {
        return fallbackKnownSkills;
    }

    public JobCandidateFeatureRequirements withFallbackKnownSkills(List<String> knownSkills) {
        return new JobCandidateFeatureRequirements(
                this.requiredSkills,
                this.minimumExperience,
                this.location,
                this.keywords,
                knownSkills
        );
    }

    private static String normalizeSkillName(String name) {
        if (name == null) {
            return "";
        }
        return name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof JobCandidateFeatureRequirements that)) return false;
        return Objects.equals(requiredSkills, that.requiredSkills) &&
                Objects.equals(minimumExperience, that.minimumExperience) &&
                Objects.equals(location, that.location) &&
                Objects.equals(keywords, that.keywords) &&
                Objects.equals(fallbackKnownSkills, that.fallbackKnownSkills);
    }

    @Override
    public int hashCode() {
        return Objects.hash(requiredSkills, minimumExperience, location, keywords, fallbackKnownSkills);
    }

    @Override
    public String toString() {
        return "JobCandidateFeatureRequirements{" +
                "requiredSkills=" + requiredSkills +
                ", minimumExperience=" + minimumExperience +
                ", location='" + location + '\'' +
                ", keywords=" + keywords +
                '}';
    }

    public static class Builder {
        private final Map<String, Integer> requiredSkills = new LinkedHashMap<>();
        private Integer minimumExperience;
        private String location;
        private final List<String> keywords = new ArrayList<>();
        private final List<String> fallbackKnownSkills = new ArrayList<>();

        public Builder requiredSkill(String skillName, int minProficiency) {
            if (skillName != null && !skillName.trim().isEmpty()) {
                this.requiredSkills.put(skillName.trim(), Math.max(1, Math.min(5, minProficiency)));
            }
            return this;
        }

        public Builder requiredSkills(Map<String, Integer> skills) {
            if (skills != null) {
                this.requiredSkills.putAll(skills);
            }
            return this;
        }

        public Builder minimumExperience(Integer minExp) {
            this.minimumExperience = minExp;
            return this;
        }

        public Builder location(String loc) {
            this.location = loc;
            return this;
        }

        public Builder keyword(String kw) {
            if (kw != null && !kw.trim().isEmpty()) {
                this.keywords.add(kw.trim());
            }
            return this;
        }

        public Builder keywords(List<String> kws) {
            if (kws != null) {
                this.keywords.addAll(kws);
            }
            return this;
        }

        public Builder fallbackKnownSkills(List<String> knownSkills) {
            if (knownSkills != null) {
                this.fallbackKnownSkills.addAll(knownSkills);
            }
            return this;
        }

        public JobCandidateFeatureRequirements build() {
            return new JobCandidateFeatureRequirements(
                    requiredSkills, minimumExperience, location, keywords, fallbackKnownSkills);
        }
    }
}
