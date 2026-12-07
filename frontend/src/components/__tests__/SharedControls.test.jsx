import React from 'react';
import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Button from '../Button';
import Loading from '../Loading';
import ErrorMessage from '../ErrorMessage';
import EmptyState from '../ui/EmptyState';
import ErrorState from '../ui/ErrorState';
import LoadingState from '../ui/LoadingState';
import StatCard from '../ui/StatCard';

describe('Shared UI controls and state components', () => {
  describe('Button', () => {
    it('renders children and invokes onClick handler when enabled', async () => {
      const user = userEvent.setup();
      const handleClick = vi.fn();

      render(<Button onClick={handleClick}>Save Changes</Button>);

      const btn = screen.getByRole('button', { name: 'Save Changes' });
      expect(btn).toBeEnabled();
      expect(btn).toHaveAttribute('type', 'button');

      await user.click(btn);
      expect(handleClick).toHaveBeenCalledTimes(1);
    });

    it('disables button and prevents clicks when disabled or loading', async () => {
      const user = userEvent.setup();
      const handleClick = vi.fn();

      const { rerender } = render(
        <Button disabled onClick={handleClick}>
          Disabled Action
        </Button>
      );

      const disabledBtn = screen.getByRole('button', { name: 'Disabled Action' });
      expect(disabledBtn).toBeDisabled();
      await user.click(disabledBtn);
      expect(handleClick).not.toHaveBeenCalled();

      rerender(
        <Button isLoading onClick={handleClick}>
          Submitting...
        </Button>
      );

      const loadingBtn = screen.getByRole('button', { name: 'Submitting...' });
      expect(loadingBtn).toBeDisabled();
      expect(loadingBtn.querySelector('svg')).toBeInTheDocument();
    });
  });

  describe('Loading and LoadingState', () => {
    it('renders accessible status indicator with default and custom messages', () => {
      const { rerender } = render(<Loading />);
      expect(screen.getByRole('status')).toHaveTextContent('Loading...');

      rerender(<Loading message="Checking session..." fullScreen />);
      const status = screen.getByRole('status');
      expect(status).toHaveTextContent('Checking session...');
      expect(status.parentElement).toHaveClass('min-h-screen');
    });

    it('renders LoadingState with accessible live region message', () => {
      render(<LoadingState message="Fetching metrics..." />);
      const status = screen.getByRole('status');
      expect(status).toHaveAttribute('aria-live', 'polite');
      expect(status).toHaveTextContent('Fetching metrics...');
    });
  });

  describe('ErrorMessage and ErrorState', () => {
    it('returns null when neither message nor children are provided', () => {
      const { container } = render(<ErrorMessage title="Ignored" />);
      expect(container).toBeEmptyDOMElement();
    });

    it('renders alert with retry and dismiss actions', async () => {
      const user = userEvent.setup();
      const onRetry = vi.fn();
      const onDismiss = vi.fn();

      render(
        <ErrorMessage
          title="Request Failed"
          message="Service timeout occurred."
          onRetry={onRetry}
          onDismiss={onDismiss}
        />
      );

      const alert = screen.getByRole('alert');
      expect(alert).toHaveTextContent('Request Failed');
      expect(alert).toHaveTextContent('Service timeout occurred.');

      await user.click(screen.getByRole('button', { name: 'Try again' }));
      expect(onRetry).toHaveBeenCalledTimes(1);

      await user.click(screen.getByRole('button', { name: 'Dismiss error' }));
      expect(onDismiss).toHaveBeenCalledTimes(1);
    });

    it('renders ErrorState alert with actionable retry button', async () => {
      const user = userEvent.setup();
      const onRetry = vi.fn();

      render(
        <ErrorState
          title="Backend Unavailable"
          message="Could not reach server."
          onRetry={onRetry}
        />
      );

      const alert = screen.getByRole('alert');
      expect(alert).toHaveTextContent('Backend Unavailable');
      expect(alert).toHaveTextContent('Could not reach server.');

      await user.click(screen.getByRole('button', { name: 'Try Again' }));
      expect(onRetry).toHaveBeenCalledTimes(1);
    });
  });

  describe('EmptyState', () => {
    it('renders heading, message, and optional action slot', () => {
      render(
        <EmptyState
          title="No Records Found"
          message="Create your first item to get started."
          action={<Button>Add Item</Button>}
        />
      );

      expect(screen.getByRole('heading', { name: 'No Records Found' })).toBeInTheDocument();
      expect(screen.getByText('Create your first item to get started.')).toBeInTheDocument();
      expect(screen.getByRole('button', { name: 'Add Item' })).toBeInTheDocument();
    });
  });

  describe('StatCard', () => {
    it('renders metric value and badge, or loading skeleton when isLoading is true', () => {
      const { rerender } = render(
        <StatCard
          title="Active Projects"
          value={7}
          description="Currently in delivery"
          badge="In Delivery"
          badgeType="info"
          isLoading={false}
        />
      );

      expect(screen.getByText('Active Projects')).toBeInTheDocument();
      expect(screen.getByText('7')).toBeInTheDocument();
      expect(screen.getByText('In Delivery')).toBeInTheDocument();
      expect(screen.getByText('Currently in delivery')).toBeInTheDocument();

      rerender(
        <StatCard
          title="Active Projects"
          value={7}
          description="Currently in delivery"
          badge="In Delivery"
          isLoading={true}
        />
      );

      expect(screen.queryByText('7')).not.toBeInTheDocument();
      expect(screen.queryByText('In Delivery')).not.toBeInTheDocument();
    });
  });
});
