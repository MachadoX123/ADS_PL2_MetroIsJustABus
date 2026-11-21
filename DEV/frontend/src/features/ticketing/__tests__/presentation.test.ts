import { describe, expect, it } from 'vitest';
import { formatValidityPolicy } from '../presentation';

describe('TASK-TKP-14 validity policy presentation', () => {
  it('shows the known policy as a readable sentence', () => {
    expect(formatValidityPolicy('FIRST_ACCEPTED_VALIDATION'))
      .toBe('Validity starts on first validation');
  });

  it('does not invent semantics for unknown policy values', () => {
    expect(formatValidityPolicy('FUTURE_POLICY_CODE')).toBe('FUTURE_POLICY_CODE');
    expect(formatValidityPolicy('Valid for one day')).toBe('Valid for one day');
  });
});
