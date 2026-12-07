package com.taskmatch.test;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.List;

/**
 * Reusable test database cleaner that purges test data from the shared PostgreSQL database
 * in strict reverse foreign-key dependency order without disabling constraints or altering schema.
 */
@Component
public class TestDatabaseCleaner {

    private static final Logger log = LoggerFactory.getLogger(TestDatabaseCleaner.class);

    private final JdbcTemplate jdbcTemplate;

    /**
     * Strict leaf-to-root deletion order derived directly from PostgreSQL foreign key constraints:
     *
     * 1. recommendation_history  - scalar IDs, no foreign keys
     * 2. task_assignments        - FK -> tasks(id), users(id)
     * 3. task_skills             - FK -> tasks(id), skills(id)
     * 4. tasks                   - FK -> projects(id)
     * 5. project_memberships     - FK -> projects(id), users(id)
     * 6. projects                - FK -> users(id)
     * 7. job_applications        - FK -> jobs(id), users(id)
     * 8. jobs                    - referenced by job_applications
     * 9. notifications           - FK -> users(id)
     * 10. user_skills            - FK -> users(id), skills(id)
     * 11. user_profiles          - FK -> users(id)
     * 12. users                  - referenced by all above parent-child tables
     * 13. skills                 - referenced by task_skills, user_skills
     */
    public static final List<String> TABLES_IN_FK_SAFE_ORDER = List.of(
            "recommendation_history",
            "task_assignments",
            "task_skills",
            "tasks",
            "project_memberships",
            "projects",
            "job_applications",
            "jobs",
            "notifications",
            "user_skills",
            "user_profiles",
            "users",
            "skills"
    );

    @Autowired
    public TestDatabaseCleaner(DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    /**
     * Cleans all transactional test tables in foreign-key safe order within an isolated new transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void clean() {
        for (String table : TABLES_IN_FK_SAFE_ORDER) {
            try {
                jdbcTemplate.execute("DELETE FROM " + table);
            } catch (Exception e) {
                log.warn("Could not delete from table {}: {}", table, e.getMessage());
            }
        }
    }
}
