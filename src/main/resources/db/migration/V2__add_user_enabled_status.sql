-- =============================================================================
-- TaskMatch Database Migration: V2__add_user_enabled_status.sql
-- Description: Add enabled status column to users table for account management
-- Database: PostgreSQL 16
-- =============================================================================

ALTER TABLE public.users ADD COLUMN IF NOT EXISTS enabled BOOLEAN NOT NULL DEFAULT TRUE;
