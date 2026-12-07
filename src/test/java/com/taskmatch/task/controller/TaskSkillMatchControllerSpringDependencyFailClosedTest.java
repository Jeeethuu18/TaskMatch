package com.taskmatch.task.controller;

import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.service.TaskSkillMatchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.UnsatisfiedDependencyException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * Focused Spring application-context and constructor tests verifying the fail-closed
 * dependency contract of {@link TaskSkillMatchController}.
 *
 * Verifies that:
 * 1. Missing {@link TaskRepository} causes an application-context startup failure
 *    (UnsatisfiedDependencyException -> NoSuchBeanDefinitionException).
 * 2. Providing all mandatory dependencies ({@link TaskSkillMatchService}, {@link UserRepository},
 *    and {@link TaskRepository}) allows the application context to start successfully.
 * 3. Direct constructor calls reject null dependencies with NullPointerException immediately.
 */
class TaskSkillMatchControllerSpringDependencyFailClosedTest {

    @Test
    @DisplayName("1. Spring application context FAILS to start when mandatory TaskRepository is missing")
    void contextStartupFails_whenTaskRepositoryIsMissing() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getBeanFactory().registerSingleton("taskSkillMatchService", mock(TaskSkillMatchService.class));
            context.getBeanFactory().registerSingleton("userRepository", mock(UserRepository.class));
            context.register(TaskSkillMatchController.class);

            assertThatThrownBy(context::refresh)
                    .isInstanceOf(UnsatisfiedDependencyException.class)
                    .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class)
                    .satisfies(ex -> {
                        Throwable rootCause = ex.getCause();
                        while (rootCause.getCause() != null) {
                            rootCause = rootCause.getCause();
                        }
                        assertThat(rootCause)
                                .isInstanceOf(NoSuchBeanDefinitionException.class)
                                .hasMessageContaining("com.taskmatch.task.TaskRepository");
                    });

            assertThat(context.isActive()).isFalse();
            assertThatThrownBy(() -> context.getBean(TaskSkillMatchController.class))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    @DisplayName("2. Spring application context FAILS to start when mandatory UserRepository is missing")
    void contextStartupFails_whenUserRepositoryIsMissing() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getBeanFactory().registerSingleton("taskSkillMatchService", mock(TaskSkillMatchService.class));
            context.getBeanFactory().registerSingleton("taskRepository", mock(TaskRepository.class));
            context.register(TaskSkillMatchController.class);

            assertThatThrownBy(context::refresh)
                    .isInstanceOf(UnsatisfiedDependencyException.class)
                    .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class);

            assertThat(context.isActive()).isFalse();
        }
    }

    @Test
    @DisplayName("3. Spring application context FAILS to start when mandatory TaskSkillMatchService is missing")
    void contextStartupFails_whenTaskSkillMatchServiceIsMissing() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getBeanFactory().registerSingleton("userRepository", mock(UserRepository.class));
            context.getBeanFactory().registerSingleton("taskRepository", mock(TaskRepository.class));
            context.register(TaskSkillMatchController.class);

            assertThatThrownBy(context::refresh)
                    .isInstanceOf(UnsatisfiedDependencyException.class)
                    .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class);

            assertThat(context.isActive()).isFalse();
        }
    }

    @Test
    @DisplayName("4. Spring application context SUCCEEDS when all mandatory dependencies are provided")
    void contextStartupSucceeds_whenAllDependenciesProvided() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getBeanFactory().registerSingleton("taskSkillMatchService", mock(TaskSkillMatchService.class));
            context.getBeanFactory().registerSingleton("userRepository", mock(UserRepository.class));
            context.getBeanFactory().registerSingleton("taskRepository", mock(TaskRepository.class));
            context.register(TaskSkillMatchController.class);

            context.refresh();

            assertThat(context.isActive()).isTrue();
            assertThat(context.containsBean("taskSkillMatchController")).isTrue();
            TaskSkillMatchController controller = context.getBean(TaskSkillMatchController.class);
            assertThat(controller).isNotNull();
        }
    }

    @Test
    @DisplayName("5. Direct constructor calls reject null dependencies immediately")
    void constructorRejectsNullDependenciesImmediately() {
        TaskSkillMatchService service = mock(TaskSkillMatchService.class);
        UserRepository userRepo = mock(UserRepository.class);
        TaskRepository taskRepo = mock(TaskRepository.class);

        assertThatThrownBy(() -> new TaskSkillMatchController(null, userRepo, taskRepo))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("TaskSkillMatchService must not be null");

        assertThatThrownBy(() -> new TaskSkillMatchController(service, null, taskRepo))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("UserRepository must not be null");

        assertThatThrownBy(() -> new TaskSkillMatchController(service, userRepo, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("TaskRepository must not be null");
    }
}
