import React from 'react';
import { describe, it, expect, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { RequireStaff } from '../components/RequireStaff';
import { useAuthStore } from '../useAuthStore';

function renderGuarded() {
  return render(
    <MemoryRouter>
      <RequireStaff>
        <div data-testid="protected-staff-content">Staff Operations</div>
      </RequireStaff>
    </MemoryRouter>
  );
}

describe('RequireStaff (RF-017, TASK-RBAC-05)', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
  });

  it('render_unauthenticatedVisitor_displaysGenericNotFound404', () => {
    renderGuarded();

    expect(screen.getByTestId('not-found-page')).toBeInTheDocument();
    expect(screen.getByText('Page Not Found')).toBeInTheDocument();
    expect(screen.queryByTestId('protected-staff-content')).not.toBeInTheDocument();
    expect(screen.queryByText(/staff|unauthorized|forbidden/i)).not.toBeInTheDocument();
  });

  it('render_authenticatedPassenger_displaysGenericNotFound404', () => {
    useAuthStore.getState().setAuth('passenger-token', {
      id: '11111111-1111-4111-8111-111111111111',
      email: 'passenger@metroisjustabus.pt',
      name: 'Ana Passenger',
      role: 'passenger',
      createdAt: '2026-11-28T18:00:00Z',
    });

    renderGuarded();

    expect(screen.getByTestId('not-found-page')).toBeInTheDocument();
    expect(screen.queryByTestId('protected-staff-content')).not.toBeInTheDocument();
    expect(screen.queryByText(/staff|unauthorized|forbidden/i)).not.toBeInTheDocument();
  });

  it('render_authenticatedStaff_rendersProtectedContent', () => {
    useAuthStore.getState().setAuth('staff-token', {
      id: 'a0e8400e-29b4-41d4-a716-446655440099',
      email: 'staff@metroisjustabus.pt',
      name: 'Staff Operator',
      role: 'staff',
      createdAt: '2026-11-28T18:00:00Z',
    });

    renderGuarded();

    expect(screen.getByTestId('protected-staff-content')).toBeInTheDocument();
    expect(screen.queryByTestId('not-found-page')).not.toBeInTheDocument();
  });
});
