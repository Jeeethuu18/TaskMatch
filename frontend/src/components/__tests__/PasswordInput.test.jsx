import React, { useState } from 'react';
import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import PasswordInput from '../PasswordInput.jsx';

describe('PasswordInput component smoke test', () => {
  it('renders masked password input and toggles visibility on checkbox interaction', async () => {
    const user = userEvent.setup();

    function ControlledPasswordHarness() {
      const [password, setPassword] = useState('');
      return (
        <PasswordInput
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
      );
    }

    render(<ControlledPasswordHarness />);

    const passwordInput = screen.getByLabelText(/^password/i);
    const toggleCheckbox = screen.getByRole('checkbox', { name: /show password/i });

    expect(passwordInput).toBeInTheDocument();
    expect(passwordInput).toHaveAttribute('type', 'password');
    expect(toggleCheckbox).toBeInTheDocument();
    expect(toggleCheckbox).not.toBeChecked();

    await user.type(passwordInput, 'MySecret123!');
    expect(passwordInput).toHaveValue('MySecret123!');

    await user.click(toggleCheckbox);
    expect(toggleCheckbox).toBeChecked();
    expect(passwordInput).toHaveAttribute('type', 'text');
    expect(passwordInput).toHaveValue('MySecret123!');

    await user.click(toggleCheckbox);
    expect(toggleCheckbox).not.toBeChecked();
    expect(passwordInput).toHaveAttribute('type', 'password');
    expect(passwordInput).toHaveValue('MySecret123!');
  });

  it('renders validation error with accessible alert role', () => {
    render(
      <PasswordInput
        value=""
        onChange={() => {}}
        error="Password is required"
      />
    );

    const alert = screen.getByRole('alert');
    expect(alert).toBeInTheDocument();
    expect(alert).toHaveTextContent('Password is required');
  });
});
