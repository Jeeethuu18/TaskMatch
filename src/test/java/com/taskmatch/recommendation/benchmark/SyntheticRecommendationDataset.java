package com.taskmatch.recommendation.benchmark;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobStatus;
import com.taskmatch.recommendation.RecommendationProfile;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureRequirements;
import com.taskmatch.skill.Skill;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserSkill;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Isolated, deterministic, test-only synthetic dataset for recommendation engine benchmarking.
 *
 * <p>Contains:
 * <ul>
 *   <li><b>50 Synthetic Candidates</b> across 5 distinct archetypes (10 candidates each):
 *     <ol>
 *       <li>Senior Backend Engineers (IDs 1–10)</li>
 *       <li>Junior / Mid Backend Developers (IDs 11–20)</li>
 *       <li>Frontend / UI Specialists (IDs 21–30)</li>
 *       <li>DevOps / Cloud Infrastructure Engineers (IDs 31–40)</li>
 *       <li>Data Engineers / Machine Learning Specialists (IDs 41–50)</li>
 *     </ol>
 *   </li>
 *   <li><b>20 Synthetic Job Openings</b> across 5 functional domains (4 jobs each):
 *     <ol>
 *       <li>Senior Backend / Java Architect (Jobs 101–104)</li>
 *       <li>Junior / Mid Backend Developer (Jobs 105–108)</li>
 *       <li>Frontend / React Engineer (Jobs 109–112)</li>
 *       <li>DevOps / Cloud Infrastructure Engineer (Jobs 113–116)</li>
 *       <li>Data Engineer / Machine Learning Specialist (Jobs 117–120)</li>
 *     </ol>
 *   </li>
 *   <li><b>1,000 Independent Ground-Truth Relevance Judgments</b> (20 jobs &times; 50 candidates) on a 0–3 graded scale:
 *     <ul>
 *       <li>3: Highly relevant (perfect archetype fit, meets/exceeds core technical requirements)</li>
 *       <li>2: Relevant (strong fit or adjacent capable archetype)</li>
 *       <li>1: Marginally relevant (tangential discipline with partial skill transferability)</li>
 *       <li>0: Not relevant (orthogonal engineering discipline)</li>
 *     </ul>
 *   </li>
 * </ul>
 * </p>
 *
 * <p>Ground-truth judgments are constructed <i>independently</i> from production recommendation formulas
 * to avoid circular evaluation. All records are isolated in-memory and never written to the persistent database.</p>
 */
public final class SyntheticRecommendationDataset {

    public static final long SEED = 42L;

    public record CandidateDefinition(
            Long id,
            String email,
            String firstName,
            String lastName,
            String title,
            int yearsOfExperience,
            String location,
            String bio,
            String archetype,
            Map<String, Integer> skills
    ) {}

    public record JobDefinition(
            Long id,
            String title,
            String description,
            String location,
            String category,
            int minExperience,
            Map<String, Integer> requiredSkills,
            List<String> keywords
    ) {}

    private final List<CandidateDefinition> candidateDefinitions;
    private final List<JobDefinition> jobDefinitions;
    private final Map<Long, Map<Long, Integer>> groundTruthRelevance;
    private final Map<String, Skill> skillsCatalog;

    private static final SyntheticRecommendationDataset INSTANCE = new SyntheticRecommendationDataset();

    public static SyntheticRecommendationDataset getInstance() {
        return INSTANCE;
    }

    private SyntheticRecommendationDataset() {
        this.candidateDefinitions = buildCandidateDefinitions();
        this.jobDefinitions = buildJobDefinitions();
        this.groundTruthRelevance = buildIndependentGroundTruth();
        this.skillsCatalog = buildSkillsCatalog();
    }

    public List<CandidateDefinition> getCandidateDefinitions() {
        return candidateDefinitions;
    }

    public List<JobDefinition> getJobDefinitions() {
        return jobDefinitions;
    }

    public Map<Long, Map<Long, Integer>> getGroundTruthRelevance() {
        return groundTruthRelevance;
    }

    public Map<Long, Integer> getGroundTruthForJob(Long jobId) {
        return groundTruthRelevance.getOrDefault(jobId, Collections.emptyMap());
    }

    public Map<String, Skill> getSkillsCatalog() {
        return skillsCatalog;
    }

    // --- Entity & Model Adapters for In-Memory Strategy Execution ---

    public List<RecommendationProfile> getCandidateProfiles() {
        List<RecommendationProfile> profiles = new ArrayList<>(candidateDefinitions.size());
        for (CandidateDefinition c : candidateDefinitions) {
            RecommendationProfile p = new RecommendationProfile(
                    c.id(),
                    c.email(),
                    Role.CANDIDATE,
                    c.firstName(),
                    c.lastName(),
                    c.title(),
                    c.yearsOfExperience(),
                    "BS Computer Science",
                    c.location(),
                    c.bio(),
                    c.skills(),
                    0,
                    0
            );
            profiles.add(p);
        }
        return Collections.unmodifiableList(profiles);
    }

    public List<User> getCandidateUsers() {
        List<User> users = new ArrayList<>(candidateDefinitions.size());
        for (CandidateDefinition c : candidateDefinitions) {
            User u = new User(c.email(), "syntheticPass123!", Role.CANDIDATE, true);
            u.setId(c.id());
            users.add(u);
        }
        return Collections.unmodifiableList(users);
    }

    public Map<Long, UserProfile> getUserProfilesMap(List<User> users) {
        Map<Long, User> userMap = new HashMap<>();
        for (User u : users) {
            userMap.put(u.getId(), u);
        }

        Map<Long, UserProfile> map = new LinkedHashMap<>();
        for (CandidateDefinition c : candidateDefinitions) {
            User user = userMap.get(c.id());
            UserProfile up = new UserProfile(user);
            up.setId(c.id() + 500L);
            up.updateBasicInfo(c.firstName(), c.lastName(), "555-010" + c.id(), c.location(), c.bio());
            up.updateProfessionalInfo(c.yearsOfExperience(), c.title(), "BS Computer Science");
            map.put(c.id(), up);
        }
        return Collections.unmodifiableMap(map);
    }

    public Map<Long, List<UserSkill>> getUserSkillsMap(List<User> users) {
        Map<Long, User> userMap = new HashMap<>();
        for (User u : users) {
            userMap.put(u.getId(), u);
        }

        Map<Long, List<UserSkill>> map = new LinkedHashMap<>();
        long skillSeq = 1000L;
        for (CandidateDefinition c : candidateDefinitions) {
            User user = userMap.get(c.id());
            List<UserSkill> userSkills = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : c.skills().entrySet()) {
                Skill skill = skillsCatalog.get(entry.getKey());
                if (skill == null) {
                    skill = new Skill(entry.getKey());
                    skill.setId(skillSeq++);
                    skillsCatalog.put(entry.getKey(), skill);
                }
                UserSkill us = new UserSkill(user, skill, entry.getValue());
                us.setId(skillSeq++);
                userSkills.add(us);
            }
            map.put(c.id(), userSkills);
        }
        return Collections.unmodifiableMap(map);
    }

    public List<Job> getJobs() {
        List<Job> jobs = new ArrayList<>(jobDefinitions.size());
        for (JobDefinition jd : jobDefinitions) {
            Job job = new Job(
                    jd.title(),
                    jd.description(),
                    jd.location(),
                    EmploymentType.FULL_TIME,
                    JobStatus.OPEN
            );
            job.setId(jd.id());
            jobs.add(job);
        }
        return Collections.unmodifiableList(jobs);
    }

    public Map<Long, JobCandidateFeatureRequirements> getFeatureRequirementsMap() {
        Map<Long, JobCandidateFeatureRequirements> map = new LinkedHashMap<>();
        for (JobDefinition jd : jobDefinitions) {
            JobCandidateFeatureRequirements reqs = JobCandidateFeatureRequirements.builder()
                    .requiredSkills(jd.requiredSkills())
                    .minimumExperience(jd.minExperience())
                    .location(jd.location())
                    .keywords(jd.keywords())
                    .fallbackKnownSkills(new ArrayList<>(skillsCatalog.keySet()))
                    .build();
            map.put(jd.id(), reqs);
        }
        return Collections.unmodifiableMap(map);
    }

    // --- Dataset Builders ---

    private static List<CandidateDefinition> buildCandidateDefinitions() {
        List<CandidateDefinition> list = new ArrayList<>(50);

        // Archetype 1: Senior Backend Engineers (IDs 1–10)
        String[] seniorLocations = {"New York", "Remote", "San Francisco", "Seattle", "Chicago",
                "New York", "Remote", "San Francisco", "Remote", "Chicago"};
        int[] seniorExp = {10, 8, 12, 9, 7, 11, 8, 10, 7, 9};

        for (int i = 1; i <= 10; i++) {
            Map<String, Integer> skills = new LinkedHashMap<>();
            skills.put("Java", 5);
            skills.put("Spring Boot", (i % 2 == 0) ? 5 : 4);
            skills.put("PostgreSQL", 4);
            skills.put("Docker", (i <= 5) ? 4 : 3);
            skills.put("Microservices", 5);
            skills.put("Git", 4);

            list.add(new CandidateDefinition(
                    (long) i,
                    "cand" + i + ".seniorbackend@taskmatch.org",
                    "SeniorBackend" + i,
                    "Engineer",
                    (i == 1 || i == 3) ? "Principal Backend Architect" : "Senior Backend Engineer",
                    seniorExp[i - 1],
                    seniorLocations[i - 1],
                    "Senior enterprise Java architect specializing in high-throughput Spring Boot microservices and SQL performance.",
                    "Senior Backend",
                    skills
            ));
        }

        // Archetype 2: Junior / Mid Backend Developers (IDs 11–20)
        String[] midLocations = {"Chicago", "Austin", "Remote", "Boston", "Atlanta",
                "Denver", "Austin", "Remote", "Chicago", "Dallas"};
        int[] midExp = {3, 2, 4, 1, 3, 2, 4, 3, 1, 2};

        for (int i = 11; i <= 20; i++) {
            int idx = i - 11;
            Map<String, Integer> skills = new LinkedHashMap<>();
            skills.put("Java", (midExp[idx] >= 3) ? 3 : 2);
            skills.put("Python", 3);
            skills.put("SQL", 3);
            skills.put("Git", 3);
            skills.put("Spring Boot", (midExp[idx] >= 3) ? 3 : 2);

            list.add(new CandidateDefinition(
                    (long) i,
                    "cand" + i + ".midbackend@taskmatch.org",
                    "MidBackend" + i,
                    "Developer",
                    (midExp[idx] <= 1) ? "Junior Java Developer" : "Backend Software Engineer",
                    midExp[idx],
                    midLocations[idx],
                    "Backend developer building REST APIs and services with Java, Python, SQL, and Spring Boot.",
                    "Junior/Mid Backend",
                    skills
            ));
        }

        // Archetype 3: Frontend / UI Specialists (IDs 21–30)
        String[] feLocations = {"San Francisco", "Seattle", "Remote", "New York", "Los Angeles",
                "Remote", "San Francisco", "Austin", "Remote", "Seattle"};
        int[] feExp = {6, 4, 7, 3, 5, 4, 6, 2, 5, 7};

        for (int i = 21; i <= 30; i++) {
            int idx = i - 21;
            Map<String, Integer> skills = new LinkedHashMap<>();
            skills.put("React", (feExp[idx] >= 5) ? 5 : 4);
            skills.put("TypeScript", 4);
            skills.put("JavaScript", 5);
            skills.put("CSS", 4);
            skills.put("HTML", 5);
            skills.put("Node.js", 3);

            list.add(new CandidateDefinition(
                    (long) i,
                    "cand" + i + ".frontend@taskmatch.org",
                    "Frontend" + i,
                    "Specialist",
                    (feExp[idx] >= 6) ? "Senior Frontend Architect" : "Frontend Software Engineer",
                    feExp[idx],
                    feLocations[idx],
                    "Frontend specialist passionate about responsive React applications, modern TypeScript, and design systems.",
                    "Frontend",
                    skills
            ));
        }

        // Archetype 4: DevOps / Cloud Platform Engineers (IDs 31–40)
        String[] devopsLocations = {"Boston", "Denver", "Remote", "Austin", "New York",
                "Remote", "Seattle", "Denver", "Remote", "Boston"};
        int[] devopsExp = {7, 5, 8, 4, 6, 9, 5, 7, 3, 6};

        for (int i = 31; i <= 40; i++) {
            int idx = i - 31;
            Map<String, Integer> skills = new LinkedHashMap<>();
            skills.put("Kubernetes", (devopsExp[idx] >= 6) ? 5 : 4);
            skills.put("Docker", 5);
            skills.put("AWS", 4);
            skills.put("Terraform", 4);
            skills.put("Linux", 5);
            skills.put("CI/CD", 4);

            list.add(new CandidateDefinition(
                    (long) i,
                    "cand" + i + ".devops@taskmatch.org",
                    "DevOps" + i,
                    "Engineer",
                    (devopsExp[idx] >= 7) ? "Principal Cloud Architect" : "DevOps / SRE Specialist",
                    devopsExp[idx],
                    devopsLocations[idx],
                    "Cloud platform and reliability engineer driving Kubernetes clusters, Infrastructure as Code, and CI/CD pipelines.",
                    "DevOps",
                    skills
            ));
        }

        // Archetype 5: Data Engineers / ML Specialists (IDs 41–50)
        String[] dataLocations = {"New York", "San Jose", "Remote", "Seattle", "San Francisco",
                "Remote", "Boston", "New York", "Remote", "Austin"};
        int[] dataExp = {6, 4, 8, 5, 7, 3, 6, 8, 4, 5};

        for (int i = 41; i <= 50; i++) {
            int idx = i - 41;
            Map<String, Integer> skills = new LinkedHashMap<>();
            skills.put("Python", 5);
            skills.put("SQL", 5);
            skills.put("Apache Spark", 4);
            skills.put("Kafka", (dataExp[idx] >= 5) ? 4 : 3);
            skills.put("Pandas", 5);
            skills.put("Machine Learning", (i % 2 == 0) ? 4 : 3);

            list.add(new CandidateDefinition(
                    (long) i,
                    "cand" + i + ".data@taskmatch.org",
                    "Data" + i,
                    "Specialist",
                    (i % 2 == 0) ? "Machine Learning Engineer" : "Senior Big Data Engineer",
                    dataExp[idx],
                    dataLocations[idx],
                    "Data and ML specialist architecting large-scale Apache Spark data pipelines, Kafka streaming, and Python ML models.",
                    "Data/ML",
                    skills
            ));
        }

        return Collections.unmodifiableList(list);
    }

    private static List<JobDefinition> buildJobDefinitions() {
        List<JobDefinition> list = new ArrayList<>(20);

        // Category 1: Senior Backend / Java Architect (Jobs 101–104)
        list.add(new JobDefinition(
                101L,
                "Senior Java Backend Architect",
                "Lead the architecture and implementation of scalable Java microservices using Spring Boot, PostgreSQL, and Docker in New York.",
                "New York",
                "Senior Backend",
                7,
                Map.of("Java", 4, "Spring Boot", 4, "PostgreSQL", 3, "Docker", 3),
                List.of("Java", "Spring Boot", "PostgreSQL", "Docker", "Microservices", "Backend")
        ));
        list.add(new JobDefinition(
                102L,
                "Principal Backend Software Engineer (Remote)",
                "Design distributed cloud microservices in Java and Spring Boot. High-scale PostgreSQL and containerized Docker environments.",
                "Remote",
                "Senior Backend",
                6,
                Map.of("Java", 4, "Spring Boot", 4, "Microservices", 4, "PostgreSQL", 3),
                List.of("Java", "Spring Boot", "Microservices", "PostgreSQL", "Backend")
        ));
        list.add(new JobDefinition(
                103L,
                "Senior Microservices Developer",
                "Build resilient enterprise microservices in San Francisco with Java, Spring Boot, PostgreSQL, and Docker container orchestration.",
                "San Francisco",
                "Senior Backend",
                6,
                Map.of("Java", 4, "Spring Boot", 4, "Docker", 3, "Microservices", 3),
                List.of("Java", "Spring Boot", "Docker", "Microservices")
        ));
        list.add(new JobDefinition(
                104L,
                "Staff Java Platform Engineer",
                "Architect core enterprise backend systems with Spring Boot, Java, and PostgreSQL. Mentor mid and junior engineers in Chicago.",
                "Chicago",
                "Senior Backend",
                8,
                Map.of("Java", 5, "Spring Boot", 4, "PostgreSQL", 4),
                List.of("Java", "Spring Boot", "PostgreSQL", "Backend")
        ));

        // Category 2: Junior / Mid Backend Developers (Jobs 105–108)
        list.add(new JobDefinition(
                105L,
                "Junior Java Backend Developer",
                "Entry-level software engineer role building RESTful APIs in Java, SQL, and Git in Chicago.",
                "Chicago",
                "Junior/Mid Backend",
                1,
                Map.of("Java", 2, "SQL", 2, "Git", 2),
                List.of("Java", "SQL", "Git", "Junior", "Backend")
        ));
        list.add(new JobDefinition(
                106L,
                "Backend Software Engineer (Mid-Level)",
                "Develop microservices and data access APIs with Java, Spring Boot, and PostgreSQL in Austin.",
                "Austin",
                "Junior/Mid Backend",
                2,
                Map.of("Java", 3, "SQL", 2, "Spring Boot", 2),
                List.of("Java", "Spring Boot", "SQL", "Backend")
        ));
        list.add(new JobDefinition(
                107L,
                "Associate Java Developer (Remote)",
                "Join our remote team developing backend business logic with Java, Python, and SQL databases.",
                "Remote",
                "Junior/Mid Backend",
                1,
                Map.of("Java", 2, "Python", 2, "SQL", 2),
                List.of("Java", "Python", "SQL", "Backend")
        ));
        list.add(new JobDefinition(
                108L,
                "Mid-Level Backend API Developer",
                "Build scalable REST API services using Java, Spring Boot, Git, and relational databases in Boston.",
                "Boston",
                "Junior/Mid Backend",
                3,
                Map.of("Java", 3, "Spring Boot", 3, "Git", 3),
                List.of("Java", "Spring Boot", "Git", "Backend")
        ));

        // Category 3: Frontend / React Engineers (Jobs 109–112)
        list.add(new JobDefinition(
                109L,
                "Senior Frontend Engineer (React / TypeScript)",
                "Lead frontend web development using React, TypeScript, HTML5, and CSS in San Francisco.",
                "San Francisco",
                "Frontend",
                5,
                Map.of("React", 4, "TypeScript", 4, "JavaScript", 4, "CSS", 3),
                List.of("React", "TypeScript", "JavaScript", "Frontend", "UI")
        ));
        list.add(new JobDefinition(
                110L,
                "React UI/UX Developer (Remote)",
                "Craft responsive, user-friendly client applications with React, modern JavaScript, and CSS styling.",
                "Remote",
                "Frontend",
                3,
                Map.of("React", 4, "JavaScript", 4, "CSS", 4, "HTML", 4),
                List.of("React", "JavaScript", "CSS", "HTML", "UI")
        ));
        list.add(new JobDefinition(
                111L,
                "Staff Frontend Architect",
                "Design modern single-page applications and component design systems using TypeScript and React in Seattle.",
                "Seattle",
                "Frontend",
                6,
                Map.of("React", 5, "TypeScript", 4, "Node.js", 3),
                List.of("React", "TypeScript", "Node.js", "Frontend")
        ));
        list.add(new JobDefinition(
                112L,
                "Frontend Web Application Developer",
                "Implement interactive web interfaces using React, JavaScript, and HTML/CSS in New York.",
                "New York",
                "Frontend",
                3,
                Map.of("React", 3, "JavaScript", 3, "HTML", 4),
                List.of("React", "JavaScript", "HTML", "Frontend")
        ));

        // Category 4: DevOps / Cloud Platform Engineers (Jobs 113–116)
        list.add(new JobDefinition(
                113L,
                "Senior DevOps & Cloud Infrastructure Engineer",
                "Manage Kubernetes clusters, AWS cloud infrastructure, and Terraform automation scripts in Boston.",
                "Boston",
                "DevOps",
                5,
                Map.of("Kubernetes", 4, "AWS", 4, "Terraform", 3, "Docker", 3),
                List.of("Kubernetes", "AWS", "Terraform", "Docker", "DevOps", "Cloud")
        ));
        list.add(new JobDefinition(
                114L,
                "Cloud Platform & SRE Specialist (Remote)",
                "Ensure high availability and continuous deployment with Kubernetes, Linux, Docker, and CI/CD pipelines.",
                "Remote",
                "DevOps",
                4,
                Map.of("Kubernetes", 4, "Linux", 4, "Docker", 4, "CI/CD", 3),
                List.of("Kubernetes", "Linux", "Docker", "CI/CD", "DevOps")
        ));
        list.add(new JobDefinition(
                115L,
                "Principal Infrastructure Architect",
                "Architect multi-region AWS cloud environments with Terraform, Kubernetes, and Linux servers in Denver.",
                "Denver",
                "DevOps",
                7,
                Map.of("AWS", 5, "Kubernetes", 4, "Terraform", 4, "Linux", 4),
                List.of("AWS", "Kubernetes", "Terraform", "Linux", "Infrastructure")
        ));
        list.add(new JobDefinition(
                116L,
                "Site Reliability Engineer (SRE)",
                "Maintain containerized infrastructure and automated deployment pipelines using Docker, Kubernetes, and Linux in Austin.",
                "Austin",
                "DevOps",
                4,
                Map.of("Docker", 4, "Kubernetes", 3, "Linux", 4),
                List.of("Docker", "Kubernetes", "Linux", "SRE", "DevOps")
        ));

        // Category 5: Data Engineers / Machine Learning Specialists (Jobs 117–120)
        list.add(new JobDefinition(
                117L,
                "Senior Big Data & Spark Engineer",
                "Develop distributed data pipelines with Python, SQL, Apache Spark, and Kafka streaming in New York.",
                "New York",
                "Data/ML",
                5,
                Map.of("Python", 4, "SQL", 4, "Apache Spark", 4, "Kafka", 3),
                List.of("Python", "SQL", "Apache Spark", "Kafka", "Data")
        ));
        list.add(new JobDefinition(
                118L,
                "Machine Learning Engineer (Remote)",
                "Build, train, and deploy predictive machine learning models using Python, Pandas, and SQL on cloud data.",
                "Remote",
                "Data/ML",
                4,
                Map.of("Python", 4, "Machine Learning", 4, "Pandas", 4, "SQL", 3),
                List.of("Python", "Machine Learning", "Pandas", "SQL", "ML")
        ));
        list.add(new JobDefinition(
                119L,
                "Principal Data Platform Architect",
                "Architect real-time streaming and ETL systems with Apache Spark, Kafka, Python, and SQL in San Jose.",
                "San Jose",
                "Data/ML",
                7,
                Map.of("Apache Spark", 4, "Kafka", 4, "Python", 4, "SQL", 4),
                List.of("Apache Spark", "Kafka", "Python", "SQL", "Data")
        ));
        list.add(new JobDefinition(
                120L,
                "Data Analytics & Pipeline Engineer",
                "Extract, transform, and analyze enterprise data using Python, Pandas, and complex SQL queries in Seattle.",
                "Seattle",
                "Data/ML",
                3,
                Map.of("Python", 4, "Pandas", 4, "SQL", 4),
                List.of("Python", "Pandas", "SQL", "Analytics")
        ));

        return Collections.unmodifiableList(list);
    }

    private static Map<Long, Map<Long, Integer>> buildIndependentGroundTruth() {
        Map<Long, Map<Long, Integer>> gt = new LinkedHashMap<>();

        // 20 jobs x 50 candidates = 1,000 independent relevance judgments
        for (long jobId = 101L; jobId <= 120L; jobId++) {
            Map<Long, Integer> jobGt = new LinkedHashMap<>(50);

            if (jobId >= 101L && jobId <= 104L) {
                // Senior Backend Jobs
                for (long cId = 1L; cId <= 50L; cId++) {
                    int grade;
                    if (cId >= 1L && cId <= 7L) {
                        grade = 3; // Senior Backend with deep Java/Spring & exp >= 8
                    } else if (cId >= 8L && cId <= 10L) {
                        grade = 2; // Senior Backend with 7-8 years exp, strong match
                    } else if (cId >= 11L && cId <= 15L) {
                        grade = 1; // Mid Backend (3-4 years exp, capable of doing junior/mid portions)
                    } else if (cId >= 16L && cId <= 20L) {
                        grade = 0; // Junior Backend (1-2 years exp, underqualified)
                    } else if (cId >= 21L && cId <= 30L) {
                        grade = 0; // Frontend
                    } else if (cId >= 31L && cId <= 35L) {
                        grade = 1; // DevOps with Docker/Linux overlap
                    } else if (cId >= 36L && cId <= 40L) {
                        grade = 0; // DevOps
                    } else if (cId >= 41L && cId <= 45L) {
                        grade = 1; // Data Engineer with SQL/Python overlap
                    } else {
                        grade = 0; // Data/ML
                    }
                    jobGt.put(cId, grade);
                }
            } else if (jobId >= 105L && jobId <= 108L) {
                // Junior / Mid Backend Jobs
                for (long cId = 1L; cId <= 50L; cId++) {
                    int grade;
                    if (cId >= 11L && cId <= 18L) {
                        grade = 3; // Mid/Junior Backend target fit
                    } else if (cId >= 19L && cId <= 20L) {
                        grade = 2; // Junior Backend 1 yr exp
                    } else if (cId >= 1L && cId <= 10L) {
                        grade = 2; // Senior Backend overqualified but fully capable
                    } else if (cId >= 21L && cId <= 30L) {
                        grade = 0; // Frontend
                    } else if (cId >= 31L && cId <= 34L) {
                        grade = 1; // DevOps with Linux/Git
                    } else if (cId >= 35L && cId <= 40L) {
                        grade = 0;
                    } else if (cId >= 41L && cId <= 44L) {
                        grade = 1; // Data with Python/SQL
                    } else {
                        grade = 0;
                    }
                    jobGt.put(cId, grade);
                }
            } else if (jobId >= 109L && jobId <= 112L) {
                // Frontend Jobs
                for (long cId = 1L; cId <= 50L; cId++) {
                    int grade;
                    if (cId >= 21L && cId <= 27L) {
                        grade = 3; // Senior / Strong Mid Frontend
                    } else if (cId >= 28L && cId <= 30L) {
                        grade = 2; // Mid Frontend
                    } else if (cId >= 11L && cId <= 14L) {
                        grade = 1; // Mid Backend with secondary fullstack JS exposure
                    } else {
                        grade = 0; // Other archetypes
                    }
                    jobGt.put(cId, grade);
                }
            } else if (jobId >= 113L && jobId <= 116L) {
                // DevOps / Cloud Jobs
                for (long cId = 1L; cId <= 50L; cId++) {
                    int grade;
                    if (cId >= 31L && cId <= 37L) {
                        grade = 3; // Senior / Lead DevOps
                    } else if (cId >= 38L && cId <= 40L) {
                        grade = 2; // Mid DevOps
                    } else if (cId >= 1L && cId <= 5L) {
                        grade = 1; // Senior Backend with deep Docker/Microservices/Linux experience
                    } else if (cId >= 41L && cId <= 43L) {
                        grade = 1; // Data Engineer with Spark/Kafka cluster deployment
                    } else {
                        grade = 0;
                    }
                    jobGt.put(cId, grade);
                }
            } else {
                // Data / ML Jobs (117–120)
                for (long cId = 1L; cId <= 50L; cId++) {
                    int grade;
                    if (cId >= 41L && cId <= 47L) {
                        grade = 3; // Senior Data / ML Engineers
                    } else if (cId >= 48L && cId <= 50L) {
                        grade = 2; // Mid Data Engineers
                    } else if (cId >= 1L && cId <= 4L) {
                        grade = 1; // Senior Backend with deep PostgreSQL/database tuning
                    } else if (cId >= 11L && cId <= 14L) {
                        grade = 1; // Mid Backend with Python and SQL
                    } else {
                        grade = 0;
                    }
                    jobGt.put(cId, grade);
                }
            }

            gt.put(jobId, Collections.unmodifiableMap(jobGt));
        }

        return Collections.unmodifiableMap(gt);
    }

    private static Map<String, Skill> buildSkillsCatalog() {
        Map<String, Skill> map = new LinkedHashMap<>();
        String[] skillNames = {
                "Java", "Spring Boot", "PostgreSQL", "Docker", "Microservices", "Git", "Python", "SQL",
                "React", "TypeScript", "JavaScript", "CSS", "HTML", "Node.js",
                "Kubernetes", "AWS", "Terraform", "Linux", "CI/CD",
                "Apache Spark", "Kafka", "Pandas", "Machine Learning"
        };
        long seq = 1L;
        for (String name : skillNames) {
            Skill skill = new Skill(name);
            skill.setId(seq++);
            map.put(name, skill);
        }
        return map;
    }
}
