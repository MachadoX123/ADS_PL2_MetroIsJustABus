import { z } from 'zod';
import { DayOfWeekSchema, DirectionSchema, OperationalConditionSchema } from '../../../types/network';
import { requestStaffNetwork } from '../network/staffNetworkApi';

const staffScheduleSchema = z.object({
  id: z.string().uuid(),
  lineId: z.string().uuid(),
  name: z.string(),
  dayOfWeek: DayOfWeekSchema,
  operationalCondition: OperationalConditionSchema,
  isActive: z.boolean(),
});

const stopTimeSchema = z.object({
  stopId: z.string().uuid(),
  expectedTime: z.string(),
});

const staffTripSchema = z.object({
  id: z.string().uuid(),
  scheduleId: z.string().uuid(),
  tripNumber: z.string(),
  direction: DirectionSchema,
  isActive: z.boolean(),
  capacity: z.number().int().nonnegative(),
  stopTimes: z.array(stopTimeSchema),
});

const tripReferenceSchema = z.object({
  id: z.string().uuid(),
  label: z.string(),
  isActive: z.boolean(),
});

export type StaffSchedule = z.infer<typeof staffScheduleSchema>;
export type ScheduleFields = Omit<StaffSchedule, 'id' | 'lineId'>;
export type StaffTrip = z.infer<typeof staffTripSchema>;
export type StopTime = z.infer<typeof stopTimeSchema>;
export type TripFields = Pick<StaffTrip, 'tripNumber' | 'direction' | 'isActive'>;

const schedulesPath = (lineId: string) => `/lines/${lineId}/schedules`;
const tripsPath = (lineId: string, scheduleId: string) => `${schedulesPath(lineId)}/${scheduleId}/planned-trips`;

export const staffTimetableApi = {
  listLineTrips: (token: string, lineId: string, signal?: AbortSignal) =>
    requestStaffNetwork(`/lines/${lineId}/planned-trips`, token, z.array(tripReferenceSchema), { signal }),
  listSchedules: (token: string, lineId: string, signal?: AbortSignal) =>
    requestStaffNetwork(schedulesPath(lineId), token, z.array(staffScheduleSchema), { signal }),
  createSchedule: (token: string, lineId: string, fields: ScheduleFields) =>
    requestStaffNetwork(schedulesPath(lineId), token, staffScheduleSchema,
      { method: 'POST', body: JSON.stringify(fields) }),
  updateSchedule: (token: string, lineId: string, scheduleId: string, fields: ScheduleFields) =>
    requestStaffNetwork(`${schedulesPath(lineId)}/${scheduleId}`, token, staffScheduleSchema,
      { method: 'PATCH', body: JSON.stringify(fields) }),
  listTrips: (token: string, lineId: string, scheduleId: string, signal?: AbortSignal) =>
    requestStaffNetwork(tripsPath(lineId, scheduleId), token, z.array(staffTripSchema), { signal }),
  createTrip: (token: string, lineId: string, scheduleId: string,
    fields: TripFields & { stopTimes: StopTime[]; capacity: number }) =>
    requestStaffNetwork(tripsPath(lineId, scheduleId), token, staffTripSchema,
      { method: 'POST', body: JSON.stringify(fields) }),
  updateTrip: (token: string, lineId: string, scheduleId: string, tripId: string,
    fields: TripFields & { stopTimes?: StopTime[] }) =>
    requestStaffNetwork(`${tripsPath(lineId, scheduleId)}/${tripId}`, token, staffTripSchema,
      { method: 'PATCH', body: JSON.stringify(fields) }),
};
