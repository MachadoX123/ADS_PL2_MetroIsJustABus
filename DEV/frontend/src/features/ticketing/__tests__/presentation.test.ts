import { describe, expect, it } from 'vitest';
import { formatValidityPolicy } from '../presentation';

describe('TASK-TKP-14 validity policy presentation', () => {
  it('shows the known policy as a readable sentence', () => {
    expect(formatValidityPolicy('FIRST_ACCEPTED_VALIDATION'))
      .toBe('Validity starts on first validation');
  });

  it('omits journey policies and values without a passenger-facing label', () => {
    expect(formatValidityPolicy('PER_JOURNEY')).toBeNull();
    expect(formatValidityPolicy('FUTURE_POLICY_CODE')).toBeNull();
    expect(formatValidityPolicy(null)).toBeNull();
  });
});
