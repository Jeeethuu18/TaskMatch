package com.taskmatch.admin;

import com.taskmatch.admin.dto.AdminUserSummaryResponse;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.user.UserProfileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Concurrency integration tests for Stage 12.6C Last-Active-Administrator safeguards.
 * Executes multi-threaded operations against the PostgreSQL database instance.
 * Verifies that {@code @Lock(LockModeType.PESSIMISTIC_WRITE)} prevents concurrent transactions
 * from leaving zero active administrators.
 * Note: This class deliberately omits class-level {@code @Transactional} so that each worker thread
 * executes within its own isolated, real database transaction.
 */
@SpringBootTest
public class AdminUserConcurrencyIntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(AdminUserConcurrencyIntegrationTest.class);

    @Autowired
    private AdminUserService adminUserService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private User adminA;
    private User adminB;

    @BeforeEach
    void setUp() {
        cleanupDatabase();

        adminA = new User("admin.a@test.com", passwordEncoder.encode("Password123!"), Role.ADMIN, true);
        adminB = new User("admin.b@test.com", passwordEncoder.encode("Password123!"), Role.ADMIN, true);

        adminA = userRepository.saveAndFlush(adminA);
        adminB = userRepository.saveAndFlush(adminB);

        assertEquals(2, userRepository.countByRoleAndEnabled(Role.ADMIN, true),
                "Precondition: exactly 2 active administrators must exist before concurrency tests");
    }

    @AfterEach
    void tearDown() {
        cleanupDatabase();
    }

    private void cleanupDatabase() {
        userProfileRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Concurrent Demotion: Two active admins attempt to demote each other simultaneously — exactly one succeeds, at least one remains active")
    void concurrentDemotion_preventsZeroActiveAdmins() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicReference<Throwable> thread1Error = new AtomicReference<>();
        AtomicReference<Throwable> thread2Error = new AtomicReference<>();

        // Thread 1: Admin A attempts to demote Admin B to EMPLOYEE
        Future<AdminUserSummaryResponse> future1 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                log.info("Thread 1: Admin A attempting to demote Admin B (id={})", adminB.getId());
                return adminUserService.updateUserRole(adminB.getId(), Role.EMPLOYEE, adminA);
            } catch (Throwable t) {
                thread1Error.set(t);
                log.info("Thread 1 demotion rejected as expected: {}", t.getMessage());
                return null;
            }
        });

        // Thread 2: Admin B attempts to demote Admin A to EMPLOYEE
        Future<AdminUserSummaryResponse> future2 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                log.info("Thread 2: Admin B attempting to demote Admin A (id={})", adminA.getId());
                return adminUserService.updateUserRole(adminA.getId(), Role.EMPLOYEE, adminB);
            } catch (Throwable t) {
                thread2Error.set(t);
                log.info("Thread 2 demotion rejected as expected: {}", t.getMessage());
                return null;
            }
        });

        // Ensure both threads are ready and waiting on the gate
        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "Both worker threads must report ready");

        // Fire both operations simultaneously
        startLatch.countDown();

        AdminUserSummaryResponse result1 = future1.get(10, TimeUnit.SECONDS);
        AdminUserSummaryResponse result2 = future2.get(10, TimeUnit.SECONDS);

        executor.shutdown();
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

        boolean thread1Succeeded = (result1 != null);
        boolean thread2Succeeded = (result2 != null);

        log.info("Concurrent demotion outcome: Thread 1 success={}, Thread 2 success={}", thread1Succeeded, thread2Succeeded);

        // Core verification: Mutual exclusion enforced by PESSIMISTIC_WRITE
        // Exactly one thread must succeed and one must be rejected
        assertTrue(thread1Succeeded ^ thread2Succeeded,
                "Exactly one concurrent demotion must succeed and the other must be rejected");

        // Database verification: At least one (and exactly one) active administrator must remain
        long activeAdminsRemaining = userRepository.countByRoleAndEnabled(Role.ADMIN, true);
        assertEquals(1, activeAdminsRemaining,
                "Database invariant: exactly 1 active administrator must remain after concurrent mutual demotion");

        // Verify rejected thread received IllegalStateException
        Throwable rejectedError = thread1Succeeded ? thread2Error.get() : thread1Error.get();
        assertNotNull(rejectedError, "The rejected thread must record an exception");
        assertTrue(rejectedError.getMessage().contains("Cannot demote the last active administrator")
                        || (rejectedError.getCause() != null && rejectedError.getCause().getMessage().contains("Cannot demote the last active administrator")),
                "Rejection reason must be last active administrator protection: " + rejectedError.getMessage());

        // Verify the surviving admin is still an active admin
        User remainingAdmin = thread1Succeeded
                ? userRepository.findById(adminA.getId()).orElseThrow()
                : userRepository.findById(adminB.getId()).orElseThrow();
        assertEquals(Role.ADMIN, remainingAdmin.getRole());
        assertTrue(remainingAdmin.isEnabled());

        // Verify the demoted user is now an EMPLOYEE
        User demotedUser = thread1Succeeded
                ? userRepository.findById(adminB.getId()).orElseThrow()
                : userRepository.findById(adminA.getId()).orElseThrow();
        assertEquals(Role.EMPLOYEE, demotedUser.getRole());
    }

    @Test
    @DisplayName("Concurrent Deactivation: Two active admins attempt to deactivate each other simultaneously — exactly one succeeds, at least one remains active")
    void concurrentDeactivation_preventsZeroActiveAdmins() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicReference<Throwable> thread1Error = new AtomicReference<>();
        AtomicReference<Throwable> thread2Error = new AtomicReference<>();

        // Thread 1: Admin A attempts to deactivate Admin B
        Future<AdminUserSummaryResponse> future1 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                log.info("Thread 1: Admin A attempting to deactivate Admin B (id={})", adminB.getId());
                return adminUserService.updateUserStatus(adminB.getId(), false, adminA);
            } catch (Throwable t) {
                thread1Error.set(t);
                log.info("Thread 1 deactivation rejected as expected: {}", t.getMessage());
                return null;
            }
        });

        // Thread 2: Admin B attempts to deactivate Admin A
        Future<AdminUserSummaryResponse> future2 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                log.info("Thread 2: Admin B attempting to deactivate Admin A (id={})", adminA.getId());
                return adminUserService.updateUserStatus(adminA.getId(), false, adminB);
            } catch (Throwable t) {
                thread2Error.set(t);
                log.info("Thread 2 deactivation rejected as expected: {}", t.getMessage());
                return null;
            }
        });

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "Both worker threads must report ready");
        startLatch.countDown();

        AdminUserSummaryResponse result1 = future1.get(10, TimeUnit.SECONDS);
        AdminUserSummaryResponse result2 = future2.get(10, TimeUnit.SECONDS);

        executor.shutdown();
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

        boolean thread1Succeeded = (result1 != null);
        boolean thread2Succeeded = (result2 != null);

        log.info("Concurrent deactivation outcome: Thread 1 success={}, Thread 2 success={}", thread1Succeeded, thread2Succeeded);

        assertTrue(thread1Succeeded ^ thread2Succeeded,
                "Exactly one concurrent deactivation must succeed and the other must be rejected");

        long activeAdminsRemaining = userRepository.countByRoleAndEnabled(Role.ADMIN, true);
        assertEquals(1, activeAdminsRemaining,
                "Database invariant: exactly 1 active administrator must remain after concurrent mutual deactivation");

        Throwable rejectedError = thread1Succeeded ? thread2Error.get() : thread1Error.get();
        assertNotNull(rejectedError, "The rejected thread must record an exception");
        assertTrue(rejectedError.getMessage().contains("Cannot deactivate the last active administrator")
                        || (rejectedError.getCause() != null && rejectedError.getCause().getMessage().contains("Cannot deactivate the last active administrator")),
                "Rejection reason must be last active administrator protection: " + rejectedError.getMessage());
    }

    @Test
    @DisplayName("Concurrent Demotion vs Deactivation: One admin demotes, other deactivates — exactly one succeeds, at least one active admin remains")
    void concurrentDemotionVsDeactivation_preventsZeroActiveAdmins() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicReference<Throwable> thread1Error = new AtomicReference<>();
        AtomicReference<Throwable> thread2Error = new AtomicReference<>();

        // Thread 1: Admin A attempts to demote Admin B to EMPLOYEE
        Future<AdminUserSummaryResponse> future1 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                return adminUserService.updateUserRole(adminB.getId(), Role.EMPLOYEE, adminA);
            } catch (Throwable t) {
                thread1Error.set(t);
                return null;
            }
        });

        // Thread 2: Admin B attempts to deactivate Admin A
        Future<AdminUserSummaryResponse> future2 = executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await(5, TimeUnit.SECONDS);
                return adminUserService.updateUserStatus(adminA.getId(), false, adminB);
            } catch (Throwable t) {
                thread2Error.set(t);
                return null;
            }
        });

        assertTrue(readyLatch.await(5, TimeUnit.SECONDS), "Both worker threads must report ready");
        startLatch.countDown();

        AdminUserSummaryResponse result1 = future1.get(10, TimeUnit.SECONDS);
        AdminUserSummaryResponse result2 = future2.get(10, TimeUnit.SECONDS);

        executor.shutdown();
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

        boolean thread1Succeeded = (result1 != null);
        boolean thread2Succeeded = (result2 != null);

        assertTrue(thread1Succeeded ^ thread2Succeeded,
                "Exactly one operation must succeed and the other must be rejected");

        long activeAdminsRemaining = userRepository.countByRoleAndEnabled(Role.ADMIN, true);
        assertEquals(1, activeAdminsRemaining,
                "Database invariant: exactly 1 active administrator must remain after cross-operation race");
    }

    @Test
    @DisplayName("Transaction Rollback: Rejected last-admin demotion rolls back cleanly without leaving partial changes")
    void rejectedOperation_rollsBackTransactionCleanly() {
        // Demote adminB first so adminA is the sole active admin
        adminUserService.updateUserRole(adminB.getId(), Role.EMPLOYEE, adminA);
        assertEquals(1, userRepository.countByRoleAndEnabled(Role.ADMIN, true));

        // Create an inactive admin caller who attempts to demote adminA (the last active admin)
        User caller = userRepository.saveAndFlush(new User("caller.admin@test.com", passwordEncoder.encode("Password123!"), Role.ADMIN, false));

        // Now caller attempts to demote adminA (the last active admin)
        // We will execute inside a transaction template to verify rollback behavior
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        boolean exceptionThrown = false;
        try {
            txTemplate.execute(status -> {
                adminUserService.updateUserRole(adminA.getId(), Role.EMPLOYEE, caller);
                return null;
            });
        } catch (IllegalStateException ex) {
            exceptionThrown = true;
            assertTrue(ex.getMessage().contains("Cannot demote the last active administrator"));
        }

        assertTrue(exceptionThrown, "Must throw IllegalStateException when attempting to demote last active admin");

        // Verify that adminA remains Role.ADMIN in the database (transaction rolled back)
        User verifiedAdminA = userRepository.findById(adminA.getId()).orElseThrow();
        assertEquals(Role.ADMIN, verifiedAdminA.getRole(), "adminA role must still be ADMIN after rollback");
        assertTrue(verifiedAdminA.isEnabled(), "adminA must still be enabled after rollback");
    }
}
