import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import React from 'react';
import { OperationalStateBadge } from '../OperationalStateBadge';

describe('OperationalStateBadge', () => {
  it('delayed_rendersAmberBadge', () => {
    render(<OperationalStateBadge state="DELAYED" />);
    const badge = screen.getByTestId('operational-state-badge');
    expect(badge).toHaveAttribute('data-state', 'DELAYED');
    expect(badge.className).toContain('amber');
  });

  it('cancelled_rendersRedBadge', () => {
    render(<OperationalStateBadge state="CANCELLED" />);
    const badge = screen.getByTestId('operational-state-badge');
    expect(badge).toHaveAttribute('data-state', 'CANCELLED');
    expect(badge.className).toContain('red');
  });

  it('normal_rendersGreenBadge', () => {
    render(<OperationalStateBadge state="NORMAL" />);
    const badge = screen.getByTestId('operational-state-badge');
    expect(badge).toHaveAttribute('data-state', 'NORMAL');
    expect(badge.className).toContain('green');
  });

  it('diverted_rendersOrangeBadge', () => {
    render(<OperationalStateBadge state="DIVERTED" />);
    const badge = screen.getByTestId('operational-state-badge');
    expect(badge).toHaveAttribute('data-state', 'DIVERTED');
    expect(badge.className).toContain('orange');
  });
});
