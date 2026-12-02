export interface StaffOverview {
  operatorId: string;
  name: string | null;
  email: string;
  role: string;
  sections: string[];
}

export class StaffApiError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.name = 'StaffApiError';
    this.code = code;
    this.status = status;
  }
}

export async function getStaffOverview(token: string): Promise<StaffOverview> {
  const response = await fetch('/api/v1/staff/overview', {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'application/json',
    },
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const code = data?.error?.code || 'UNKNOWN_ERROR';
    const message = data?.error?.message || 'Unable to load staff overview';
    throw new StaffApiError(code, message, response.status);
  }

  if (!data || !Array.isArray(data.sections)) {
    throw new StaffApiError('INVALID_RESPONSE', 'Invalid response from staff API', response.status);
  }

  return data as StaffOverview;
}
