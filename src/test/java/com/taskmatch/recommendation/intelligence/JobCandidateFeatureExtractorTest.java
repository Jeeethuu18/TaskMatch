package com.taskmatch.recommendation.intelligence;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobStatus;
import com.taskmatch.recommendation.RecommendationProfile;
import com.taskmatch.skill.Skill;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserSkill;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JobCandidateFeatureExtractor Tests")
class JobCandidateFeatureExtractorTest {

    private JobCandidateFeatureExtractor extractor;
    private Job standardJob;
    private User standardUser;

    @BeforeEach
    void setUp() {
        extractor = new JobCandidateFeatureExtractor();

        standardJob = new Job(
                "Senior Java Engineer",
                "Looking for a Senior Java Engineer with Spring Boot and AWS experience.",
                "New York, NY",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        );
        standardJob.setId(100L);

        standardUser = new User("candidate@example.com", "secret", Role.CANDIDATE);
        standardUser.setId(200L);
    }

    private UserSkill createUserSkill(User user, String skillName, int proficiency) {
        Skill skill = new Skill(skillName);
        return new UserSkill(user, skill, proficiency);
    }

    private UserProfile createUserProfile(User user, Integer yearsExp, String location, String title, String bio, String education) {
        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo("John", "Doe", "555-1234", location, bio);
        profile.updateProfessionalInfo(yearsExp, title, education);
        return profile;
    }

    @Nested
    @DisplayName("Skill Alignment Tests")
    class SkillAlignmentTests {

        @Test
        @DisplayName("Complete skill match: all required skills present with sufficient proficiency")
        void testCompleteSkillMatch() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("Java", 4)
                    .requiredSkill("Spring Boot", 3)
                    .build();

            List<UserSkill> skills = List.of(
                    createUserSkill(standardUser, "Java", 4),
                    createUserSkill(standardUser, "Spring Boot", 3)
            );

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, skills, reqs);

            assertEquals(1.0, result.getSkillCoverage(), 1e-6);
            assertEquals(1.0, result.getSkillProficiency(), 1e-6);
        }

        @Test
        @DisplayName("Partial proficiency: candidate has skill but below required proficiency")
        void testPartialProficiency() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("Java", 4)
                    .build();

            List<UserSkill> skills = List.of(
                    createUserSkill(standardUser, "Java", 2)
            );

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, skills, reqs);

            assertEquals(1.0, result.getSkillCoverage(), 1e-6);
            assertEquals(0.5, result.getSkillProficiency(), 1e-6); // 2/4 = 0.5
        }

        @Test
        @DisplayName("Missing skill: candidate only possesses 1 of 2 required skills")
        void testMissingSkill() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("Java", 4)
                    .requiredSkill("Docker", 3)
                    .build();

            List<UserSkill> skills = List.of(
                    createUserSkill(standardUser, "Java", 4)
            );

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, skills, reqs);

            assertEquals(0.5, result.getSkillCoverage(), 1e-6); // 1 out of 2 present
            assertEquals(0.5, result.getSkillProficiency(), 1e-6); // (1.0 + 0.0) / 2 = 0.5
        }

        @Test
        @DisplayName("Extra candidate skills must NOT inflate the score")
        void testExtraCandidateSkillsDoNotInflateScore() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("Java", 3)
                    .build();

            List<UserSkill> skills = List.of(
                    createUserSkill(standardUser, "Java", 5),
                    createUserSkill(standardUser, "Python", 5),
                    createUserSkill(standardUser, "Kubernetes", 5)
            );

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, skills, reqs);

            assertEquals(1.0, result.getSkillCoverage(), 1e-6);
            assertEquals(1.0, result.getSkillProficiency(), 1e-6); // Capped at 1.0, no extra inflation
        }

        @Test
        @DisplayName("Case-insensitive skill matching")
        void testCaseInsensitiveSkillMatching() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("java", 3)
                    .build();

            List<UserSkill> skills = List.of(
                    createUserSkill(standardUser, "JAVA", 3)
            );

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, skills, reqs);

            assertEquals(1.0, result.getSkillCoverage(), 1e-6);
            assertEquals(1.0, result.getSkillProficiency(), 1e-6);
        }

        @Test
        @DisplayName("Whitespace normalization in skill matching")
        void testWhitespaceNormalizationInSkillMatching() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("  Spring   Boot  ", 3)
                    .build();

            List<UserSkill> skills = List.of(
                    createUserSkill(standardUser, "Spring Boot", 3)
            );

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, skills, reqs);

            assertEquals(1.0, result.getSkillCoverage(), 1e-6);
            assertEquals(1.0, result.getSkillProficiency(), 1e-6);
        }

        @Test
        @DisplayName("No required skills defaults to 1.0 for coverage and proficiency")
        void testNoRequiredSkillsDefaultsToOne() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.empty();

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, List.of(), reqs);

            assertEquals(1.0, result.getSkillCoverage(), 1e-6);
            assertEquals(1.0, result.getSkillProficiency(), 1e-6);
        }
    }

    @Nested
    @DisplayName("Experience Alignment Tests")
    class ExperienceAlignmentTests {

        @Test
        @DisplayName("Experience requirement absent yields 1.0")
        void testExperienceRequirementAbsent() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.empty();
            UserProfile profile = createUserProfile(standardUser, 2, "NY", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(1.0, result.getExperienceAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Experience requirement zero yields 1.0")
        void testExperienceRequirementZero() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .minimumExperience(0)
                    .build();
            UserProfile profile = createUserProfile(standardUser, 0, "NY", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(1.0, result.getExperienceAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Exact experience match yields 1.0")
        void testExperienceExactMatch() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .minimumExperience(5)
                    .build();
            UserProfile profile = createUserProfile(standardUser, 5, "NY", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(1.0, result.getExperienceAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Candidate exceeds experience requirement yields 1.0")
        void testCandidateExceedsExperienceRequirement() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .minimumExperience(3)
                    .build();
            UserProfile profile = createUserProfile(standardUser, 8, "NY", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(1.0, result.getExperienceAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Candidate below experience requirement yields proportional ratio")
        void testCandidateBelowExperienceRequirement() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .minimumExperience(4)
                    .build();
            UserProfile profile = createUserProfile(standardUser, 2, "NY", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(0.5, result.getExperienceAlignment(), 1e-6); // 2/4 = 0.5
        }

        @Test
        @DisplayName("Missing candidate experience when requirement > 0 yields 0.0")
        void testMissingCandidateExperience() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .minimumExperience(3)
                    .build();

            // Profile with null years
            UserProfile profileNullYears = createUserProfile(standardUser, null, "NY", "Dev", "Bio", "BSc");
            JobCandidateFeatureExtractionResult res1 = extractor.extractResult(
                    standardJob, standardUser, profileNullYears, List.of(), reqs);
            assertEquals(0.0, res1.getExperienceAlignment(), 1e-6);

            // Null profile
            JobCandidateFeatureExtractionResult res2 = extractor.extractResult(
                    standardJob, standardUser, null, List.of(), reqs);
            assertEquals(0.0, res2.getExperienceAlignment(), 1e-6);
        }
    }

    @Nested
    @DisplayName("Location Alignment Tests")
    class LocationAlignmentTests {

        @Test
        @DisplayName("Exact location match yields 1.0")
        void testLocationExactMatch() {
            standardJob.setLocation("San Francisco, CA");
            UserProfile profile = createUserProfile(standardUser, 3, "San Francisco, CA", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), null);

            assertEquals(1.0, result.getLocationAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Case-insensitive location match yields 1.0")
        void testLocationCaseInsensitiveMatch() {
            standardJob.setLocation("London, UK");
            UserProfile profile = createUserProfile(standardUser, 3, "london, uk", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), null);

            assertEquals(1.0, result.getLocationAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Whitespace-normalized location match yields 1.0")
        void testLocationWhitespaceNormalization() {
            standardJob.setLocation("  Austin,    TX  ");
            UserProfile profile = createUserProfile(standardUser, 3, "Austin, TX", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), null);

            assertEquals(1.0, result.getLocationAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Location mismatch yields 0.0")
        void testLocationMismatch() {
            standardJob.setLocation("Seattle, WA");
            UserProfile profile = createUserProfile(standardUser, 3, "Miami, FL", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), null);

            assertEquals(0.0, result.getLocationAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Missing job location yields 1.0")
        void testLocationMissingJobLocation() {
            standardJob.setLocation(null);
            UserProfile profile = createUserProfile(standardUser, 3, "Miami, FL", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), null);

            assertEquals(1.0, result.getLocationAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Missing candidate location while job location exists yields 0.0")
        void testLocationMissingCandidateLocation() {
            standardJob.setLocation("Boston, MA");
            UserProfile profile = createUserProfile(standardUser, 3, null, "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), null);

            assertEquals(0.0, result.getLocationAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Both locations missing yields 1.0")
        void testLocationBothMissing() {
            standardJob.setLocation(null);
            UserProfile profile = createUserProfile(standardUser, 3, null, "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), null);

            assertEquals(1.0, result.getLocationAlignment(), 1e-6);
        }
    }

    @Nested
    @DisplayName("Keyword / Title Alignment Tests")
    class KeywordAlignmentTests {

        @Test
        @DisplayName("Exact keyword match in candidate profile")
        void testKeywordsExactMatches() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .keyword("microservices")
                    .build();

            UserProfile profile = createUserProfile(
                    standardUser, 4, "NY", "Microservices Architect", "Experienced in microservices", "MIT");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(1.0, result.getKeywordAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Case-normalized keyword match")
        void testKeywordsCaseNormalization() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .keyword("KUBERNETES")
                    .build();

            UserProfile profile = createUserProfile(
                    standardUser, 4, "NY", "DevOps", "Expert in kubernetes and cloud", "Stanford");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(1.0, result.getKeywordAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Token boundary check prevents partial word false positives")
        void testKeywordsTokenBoundaries() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .keyword("java")
                    .build();

            // Candidate only mentions "javascript", not "java"
            UserProfile profile = createUserProfile(
                    standardUser, 2, "NY", "Frontend Engineer", "Proficient in javascript and html", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(0.0, result.getKeywordAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Partial/non-word matches rejected")
        void testKeywordsPartialNonWordMatchesRejected() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .keyword("script")
                    .build();

            // Candidate mentions "description", containing "script" substring
            UserProfile profile = createUserProfile(
                    standardUser, 2, "NY", "Developer", "Job description matched", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(0.0, result.getKeywordAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Multiple keywords calculate matched ratio")
        void testKeywordsMultipleKeywords() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .keyword("aws")
                    .keyword("docker")
                    .keyword("graphql")
                    .build();

            UserProfile profile = createUserProfile(
                    standardUser, 3, "NY", "Fullstack", "AWS certified, proficient in Docker containers", "Degree");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            // 2 out of 3 matched: aws, docker
            assertEquals(2.0 / 3.0, result.getKeywordAlignment(), 1e-5);
        }

        @Test
        @DisplayName("No keyword requirements defaults to 1.0")
        void testNoKeywordRequirementsDefaultsToOne() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.empty();
            UserProfile profile = createUserProfile(standardUser, 2, "NY", "Dev", "Bio", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            assertEquals(1.0, result.getKeywordAlignment(), 1e-6);
        }

        @Test
        @DisplayName("Fallback skill-name behavior when no explicit keywords supplied")
        void testFallbackSkillNameBehavior() {
            // Job mentions "Spring Boot" and "AWS" in title & description
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .fallbackKnownSkills(List.of("Spring Boot", "AWS", "Python", "Kubernetes"))
                    .build();

            // Candidate profile mentions "Spring Boot" but not "AWS"
            UserProfile profile = createUserProfile(
                    standardUser, 3, "NY", "Spring Boot Developer", "Passionate about enterprise backend", "BSc");

            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, profile, List.of(), reqs);

            // Derived keywords from job: "Spring Boot", "AWS" (2 keywords)
            // Candidate matches "Spring Boot" (1 out of 2) -> 0.5
            assertEquals(0.5, result.getKeywordAlignment(), 1e-6);
        }
    }

    @Nested
    @DisplayName("Feature Vector Invariants & Contracts")
    class FeatureVectorInvariantsTests {

        @Test
        @DisplayName("Feature vector must have exact 5 dimensions in deterministic order")
        void testExactFeatureOrdering() {
            JobCandidateFeatureExtractionResult result = extractor.extractResult(
                    standardJob, standardUser, null, List.of(), JobCandidateFeatureRequirements.empty());

            RecommendationFeatureVector vector = result.getFeatureVector();

            assertEquals(5, vector.size());
            assertEquals(JobCandidateFeatureExtractor.FEATURE_NAMES, vector.getFeatureNames());
            assertEquals("skill_coverage", vector.getFeatureNames().get(0));
            assertEquals("skill_proficiency", vector.getFeatureNames().get(1));
            assertEquals("experience_alignment", vector.getFeatureNames().get(2));
            assertEquals("location_alignment", vector.getFeatureNames().get(3));
            assertEquals("keyword_alignment", vector.getFeatureNames().get(4));
        }

        @Test
        @DisplayName("All vector values must be finite and in [0.0, 1.0]")
        void testAllValuesInZeroToOneAndFinite() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("Java", 4)
                    .minimumExperience(5)
                    .location("New York, NY")
                    .keyword("backend")
                    .build();

            UserProfile profile = createUserProfile(standardUser, 3, "New York, NY", "Backend Dev", "Bio", "BSc");
            List<UserSkill> skills = List.of(createUserSkill(standardUser, "Java", 2));

            RecommendationFeatureVector vector = extractor.extract(
                    standardJob, standardUser, profile, skills, reqs);

            for (int i = 0; i < vector.size(); i++) {
                double val = vector.getValue(i);
                assertFalse(Double.isNaN(val));
                assertFalse(Double.isInfinite(val));
                assertTrue(val >= 0.0 && val <= 1.0, "Value at " + i + " was " + val);
            }
        }

        @Test
        @DisplayName("Deterministic repeated extraction yields identical results")
        void testDeterministicRepeatedExtraction() {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("Java", 3)
                    .minimumExperience(2)
                    .build();

            UserProfile profile = createUserProfile(standardUser, 3, "New York, NY", "Dev", "Bio", "BSc");
            List<UserSkill> skills = List.of(createUserSkill(standardUser, "Java", 3));

            RecommendationFeatureVector v1 = extractor.extract(standardJob, standardUser, profile, skills, reqs);
            RecommendationFeatureVector v2 = extractor.extract(standardJob, standardUser, profile, skills, reqs);

            assertEquals(v1, v2);
            assertEquals(v1.hashCode(), v2.hashCode());
        }

        @Test
        @DisplayName("Should reject null Job target or Candidate user")
        void testNullHandling() {
            assertThrows(NullPointerException.class, () ->
                    extractor.extractResult(null, standardUser, null, List.of(), null));
            assertThrows(NullPointerException.class, () ->
                    extractor.extractResult(standardJob, (User) null, null, List.of(), null));
            assertThrows(NullPointerException.class, () ->
                    extractor.extractResult(standardJob, (RecommendationProfile) null, null));
        }

        @Test
        @DisplayName("Implements RecommendationFeatureExtractor<Job, User> interface")
        void testRecommendationFeatureExtractorInterfaceImplementation() {
            RecommendationFeatureExtractor<Job, User> genericExtractor = extractor;
            RecommendationFeatureVector vector = genericExtractor.extract(standardJob, standardUser);

            assertNotNull(vector);
            assertEquals(5, vector.size());
        }

        @Test
        @DisplayName("Supports feature extraction directly from RecommendationProfile")
        void testExtractionUsingRecommendationProfile() {
            RecommendationProfile profile = new RecommendationProfile(
                    standardUser.getId(), standardUser.getEmail(), Role.CANDIDATE,
                    "Alice", "Smith", "Lead Architect", 7, "Master",
                    "New York, NY", "Passionate architect",
                    Map.of("Java", 5, "Spring Boot", 4),
                    0, 0
            );

            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkill("Java", 4)
                    .minimumExperience(5)
                    .location("New York, NY")
                    .keyword("architect")
                    .build();

            JobCandidateFeatureExtractionResult result = extractor.extractResult(standardJob, profile, reqs);

            assertEquals(1.0, result.getSkillCoverage(), 1e-6);
            assertEquals(1.0, result.getSkillProficiency(), 1e-6);
            assertEquals(1.0, result.getExperienceAlignment(), 1e-6);
            assertEquals(1.0, result.getLocationAlignment(), 1e-6);
            assertEquals(1.0, result.getKeywordAlignment(), 1e-6);
            assertNotNull(result.getSummary());
            assertTrue(result.getSummary().contains("coverage=1.00"));
        }
    }
}
