import { useMutation, useQueryClient } from '@tanstack/react-query';
import { linesQueryKeys } from '../../network/useLinesApi';
import { schedulesQueryKeys } from '../../network/useSchedulesApi';
import { stopsQueryKeys } from '../../network/useStopsApi';

const staffNetworkKey = ['staff', 'network'] as const;

export const staffNetworkKeys = {
  lines: [...staffNetworkKey, 'lines'] as const,
  stops: [...staffNetworkKey, 'stops'] as const,
  lineStops: (id: string) => [...staffNetworkKey, 'lines', id, 'stops'] as const,
  lineTrips: (id: string) => [...staffNetworkKey, 'lines', id, 'planned-trips'] as const,
  schedules: (lineId: string) => [...staffNetworkKey, 'lines', lineId, 'schedules'] as const,
  trips: (lineId: string, scheduleId: string) =>
    [...staffNetworkKey, 'lines', lineId, 'schedules', scheduleId, 'trips'] as const,
};

export function useStaffNetworkMutation<TData, TInput>(mutationFn: (input: TInput) => Promise<TData>) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: staffNetworkKey }),
        queryClient.invalidateQueries({ queryKey: linesQueryKeys.all }),
        queryClient.invalidateQueries({ queryKey: stopsQueryKeys.all }),
        queryClient.invalidateQueries({ queryKey: schedulesQueryKeys.all }),
      ]);
    },
  });
}
