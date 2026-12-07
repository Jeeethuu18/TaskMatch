package com.taskmatch.test;

import org.springframework.context.ApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.support.AbstractTestExecutionListener;

/**
 * Spring TestExecutionListener that ensures the shared PostgreSQL test database
 * is purged in strict foreign-key safe dependency order before each test executes.
 *
 * Runs at order 3000 (after DependencyInjection at 2000, before Transactional at 4000).
 */
public class DatabaseCleanupTestExecutionListener extends AbstractTestExecutionListener implements Ordered {

    @Override
    public int getOrder() {
        return 3000;
    }

    @Override
    public void beforeTestClass(TestContext testContext) {
        cleanIfPossible(testContext);
    }

    @Override
    public void beforeTestMethod(TestContext testContext) {
        cleanIfPossible(testContext);
    }

    @Override
    public void afterTestClass(TestContext testContext) {
        cleanIfPossible(testContext);
    }

    private void cleanIfPossible(TestContext testContext) {
        try {
            ApplicationContext ac = testContext.getApplicationContext();
            if (ac != null && ac.containsBean("testDatabaseCleaner")) {
                TestDatabaseCleaner cleaner = ac.getBean(TestDatabaseCleaner.class);
                cleaner.clean();
            }
        } catch (Exception ignored) {
            // Context not available or bean not registered (e.g. non-SpringBootTest tests)
        }
    }
}
