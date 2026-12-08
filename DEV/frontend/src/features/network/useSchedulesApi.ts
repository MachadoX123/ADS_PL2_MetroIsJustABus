import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';
import {
  getSchedulesByLineId,
  getSchedulesByLineIdWithDetails,
  getScheduleById,
  getSchedulesByCondition,
  getTripOccupancy,
  NetworkApiError,
  updatePlannedTripCapacity,
  type UpdatePlannedTripCapacity,
} from './networkApi';
import type { LineSummary, PlannedTrip, Schedule, ScheduleSummary, DayOfWeek, OperationalCondition, TripOccupancyResponse } from '../../types/network';

// Query keys
export const schedulesQueryKeys = {
  all: ['schedules'] as const,
  byLineId: (lineId: string) => ['schedules', lineId] as const,
  byLineIdWithDetails: (lineId: string) => ['schedules', lineId, 'withDetails'] as const,
  tripOccupancy: (lineId: string, date: string, staffId: string | null) =>
    ['schedules', lineId, 'tripOccupancy', date, staffId ? ['staff', staffId] : ['public']] as const,
  byId: (lineId: string, scheduleId: string) => ['schedules', lineId, scheduleId] as const,
  byCondition: (lineId: string, dayOfWeek: DayOfWeek, condition: OperationalCondition) => 
    ['schedules', lineId, 'condition', dayOfWeek, condition] as const,
};

export function useSchedulesByLineId(lineId: string | undefined) {
  return useQuery<ScheduleSummary[], NetworkApiError>({
    queryKey: schedulesQueryKeys.byLineId(lineId || ''),
    queryFn: () => getSchedulesByLineId(lineId || ''),
    enabled: !!lineId,
  });
}

export function useSchedulesByLineIdWithDetails(lineId: string | undefined) {
  return useQuery<Schedule[], NetworkApiError>({
    queryKey: schedulesQueryKeys.byLineIdWithDetails(lineId || ''),
    queryFn: () => getSchedulesByLineIdWithDetails(lineId || ''),
    enabled: !!lineId,
  });
}

/**
 * Planned trips of every line — used to resolve TRIP/OCCURRENCE subscription
 * targets to display names anywhere on the page, not just for the line
 * currently selected in a form.
 */
export function useAllPlannedTrips(lines: LineSummary[] | undefined) {
  return useQuery<PlannedTrip[], NetworkApiError>({
    queryKey: ['schedules', 'allLines', 'withDetails'],
    queryFn: async () => {
      const allSchedules = await Promise.all(
        (lines ?? []).map((l) => getSchedulesByLineIdWithDetails(l.id))
      );
      return allSchedules.flat().flatMap((s) => s.plannedTrips);
    },
    enabled: !!lines && lines.length > 0,
  });
}

export function useTripOccupancy(
  lineId: string,
  serviceDate: string,
  staff: { id: string; token: string } | null,
) {
  return useQuery<TripOccupancyResponse, NetworkApiError>({
    queryKey: schedulesQueryKeys.tripOccupancy(lineId, serviceDate, staff?.id ?? null),
    queryFn: ({ signal }) => getTripOccupancy(lineId, serviceDate, staff?.token ?? null, signal),
    enabled: Boolean(lineId),
  });
}

export function useScheduleById(lineId: string | undefined, scheduleId: string | undefined) {
  return useQuery<Schedule, NetworkApiError>({
    queryKey: schedulesQueryKeys.byId(lineId || '', scheduleId || ''),
    queryFn: () => getScheduleById(lineId || '', scheduleId || ''),
    enabled: !!lineId && !!scheduleId,
  });
}

export function useUpdatePlannedTripCapacity(lineId: string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (update: UpdatePlannedTripCapacity) => updatePlannedTripCapacity(lineId, update),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: schedulesQueryKeys.byLineId(lineId) }),
  });
}

export function useSchedulesByCondition(
  lineId: string | undefined,
  dayOfWeek: DayOfWeek,
  operationalCondition: OperationalCondition = 'NORMAL'
) {
  return useQuery<Schedule[], NetworkApiError>({
    queryKey: schedulesQueryKeys.byCondition(lineId || '', dayOfWeek, operationalCondition),
    queryFn: () => getSchedulesByCondition(lineId || '', dayOfWeek, operationalCondition),
    enabled: !!lineId,
  });
}

export function usePrefetchSchedules(queryClient: QueryClient) {
  return {
    prefetchByLineId: (lineId: string) => queryClient.prefetchQuery({
      queryKey: schedulesQueryKeys.byLineId(lineId),
      queryFn: () => getSchedulesByLineId(lineId),
    }),
    prefetchByLineIdWithDetails: (lineId: string) => queryClient.prefetchQuery({
      queryKey: schedulesQueryKeys.byLineIdWithDetails(lineId),
      queryFn: () => getSchedulesByLineIdWithDetails(lineId),
    }),
    prefetchById: (lineId: string, scheduleId: string) => queryClient.prefetchQuery({
      queryKey: schedulesQueryKeys.byId(lineId, scheduleId),
      queryFn: () => getScheduleById(lineId, scheduleId),
    }),
  };
}
