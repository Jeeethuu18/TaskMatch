package com.taskmatch.skill;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Initializes the default system Skill Catalog upon application startup.
 * Ensures safe, case-insensitive, idempotent population of canonical skills.
 */
@Component
public class SkillCatalogInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SkillCatalogInitializer.class);

    public static final List<String> INITIAL_SKILL_CATALOG = List.of(
            // Programming Languages (13)
            "Java",
            "Python",
            "JavaScript",
            "TypeScript",
            "C",
            "C++",
            "C#",
            "Go",
            "Kotlin",
            "Swift",
            "PHP",
            "Ruby",
            "SQL",

            // Backend / Frameworks (12)
            "Spring Boot",
            "Spring Framework",
            "Spring Security",
            "Hibernate",
            "JPA",
            "Node.js",
            "Express.js",
            "Django",
            "Flask",
            "FastAPI",
            ".NET",
            "ASP.NET Core",

            // Frontend (6)
            "React",
            "Angular",
            "Vue.js",
            "HTML",
            "CSS",
            "Tailwind CSS",

            // Databases (6)
            "PostgreSQL",
            "MySQL",
            "MongoDB",
            "Redis",
            "Oracle",
            "Microsoft SQL Server",

            // Cloud / DevOps (9)
            "Docker",
            "Kubernetes",
            "AWS",
            "Microsoft Azure",
            "Google Cloud Platform",
            "GitHub Actions",
            "Jenkins",
            "Terraform",
            "Linux",

            // Software Engineering (10)
            "Git",
            "GitHub",
            "REST API",
            "Microservices",
            "Data Structures",
            "Algorithms",
            "Object-Oriented Programming",
            "System Design",
            "Unit Testing",
            "Integration Testing",

            // Data / AI (9)
            "Machine Learning",
            "Data Science",
            "Data Analytics",
            "Pandas",
            "NumPy",
            "scikit-learn",
            "TensorFlow",
            "PyTorch",
            "Natural Language Processing",

            // Management & HR (8)
            "Recruitment",
            "Talent Acquisition",
            "Workforce Planning",
            "Project Management",
            "Team Leadership",
            "Agile",
            "Human Resources",
            "Operations Management"
    );

    private final SkillRepository skillRepository;

    public SkillCatalogInitializer(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    @Override
    public void run(String... args) {
        initializeCatalog();
    }

    /**
     * Idempotently seeds missing canonical skills into the catalog.
     * Existing records and case-insensitive duplicates are left untouched.
     *
     * @return summary result of the initialization operation
     */
    @Transactional
    public InitializationResult initializeCatalog() {
        return initializeCatalog(INITIAL_SKILL_CATALOG);
    }

    /**
     * Seeds missing skills from a specified catalog list.
     *
     * @param skillsToSeed list of skill names to initialize
     * @return summary result of the initialization operation
     */
    @Transactional
    public InitializationResult initializeCatalog(List<String> skillsToSeed) {
        log.info("Skill catalog initialization started");
        int createdCount = 0;
        int preservedCount = 0;

        for (String skillName : skillsToSeed) {
            String trimmedName = skillName.trim();
            if (skillRepository.existsByNameIgnoreCase(trimmedName)) {
                preservedCount++;
            } else {
                skillRepository.save(new Skill(trimmedName));
                createdCount++;
            }
        }

        if (createdCount > 0) {
            log.info("Created {} missing skills (preserved {} existing skills). Total catalog: {}",
                    createdCount, preservedCount, skillsToSeed.size());
        } else {
            log.info("Skill catalog is already up-to-date ({} existing skills verified)", preservedCount);
        }
        log.info("Skill catalog initialization completed");

        return new InitializationResult(createdCount, preservedCount, skillsToSeed.size());
    }

    public record InitializationResult(int created, int preserved, int totalCatalog) {}
}
