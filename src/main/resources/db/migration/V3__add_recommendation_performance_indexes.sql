-- =============================================================================
-- TaskMatch Database Migration: V3__add_recommendation_performance_indexes.sql
-- Description: Add B-tree indexes supporting recommendation, task matching,
--              and workforce assignment queries identified in Stage 12.7.6A
-- Database: PostgreSQL 16
-- =============================================================================

-- Candidate-facing & recruiter job recommendation queries filter on jobs.status (e.g., OPEN)
CREATE INDEX IF NOT EXISTS idx_jobs_status
    ON public.jobs USING btree (status);

-- Candidate/employee bulk profile lookups filter on users.role (and optionally enabled)
CREATE INDEX IF NOT EXISTS idx_users_role_enabled
    ON public.users USING btree (role, enabled);

-- Task skill matching filters open/backlog statuses (TODO, IN_PROGRESS)
CREATE INDEX IF NOT EXISTS idx_tasks_status
    ON public.tasks USING btree (status);

-- Project/manager-scoped task queries filter by project_id and status
CREATE INDEX IF NOT EXISTS idx_tasks_project_status
    ON public.tasks USING btree (project_id, status);

-- Workload capacity and employee recommendation queries filter by task_assignments.employee_id
CREATE INDEX IF NOT EXISTS idx_task_assignments_employee_id
    ON public.task_assignments USING btree (employee_id);
