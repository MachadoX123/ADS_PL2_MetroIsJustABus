import { useQuery, useMutation, useQueryClient, type QueryClient } from '@tanstack/react-query';
import { linesQueryKeys } from '../network/useLinesApi';
import { stopsQueryKeys } from '../network/useStopsApi';
import { schedulesQueryKeys } from '../network/useSchedulesApi';
import type { DisruptionStatus, CreateDisruptionRequest, UpdateDisruptionRequest } from '../../types/disruption';
import {
  getDisruptions,
  getDisruption,
  getDisruptionHistory,
  createDisruption,
  updateDisruption,
  resolveDisruption,
  DisruptionApiError,
} from './disruptionApi';

export const disruptionsQueryKey = ['disruptions'] as const;

async function invalidateDisruptionViews(queryClient: QueryClient) {
  await Promise.all([
    queryClient.invalidateQueries({ queryKey: disruptionsQueryKey }),
    queryClient.invalidateQueries({ queryKey: ['staff', 'history', 'disruptions'] }),
    queryClient.invalidateQueries({ queryKey: linesQueryKeys.all }),
    queryClient.invalidateQueries({ queryKey: stopsQueryKeys.all }),
    queryClient.invalidateQueries({ queryKey: schedulesQueryKeys.all }),
  ]);
}

export function useDisruptions(status?: DisruptionStatus) {
  return useQuery({
    queryKey: [...disruptionsQueryKey, status ?? 'all'],
    queryFn: () => getDisruptions(status),
  });
}

export function useDisruption(id: string) {
  return useQuery({
    queryKey: [...disruptionsQueryKey, id],
    queryFn: () => getDisruption(id),
    enabled: !!id,
  });
}

export function useDisruptionHistory(id: string) {
  return useQuery({
    queryKey: ['disruptions', id, 'history'],
    queryFn: () => getDisruptionHistory(id),
    enabled: !!id,
  });
}

export function useCreateDisruption() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dto: CreateDisruptionRequest) => createDisruption(dto),
    onSuccess: () => invalidateDisruptionViews(queryClient),
  });
}

export function useUpdateDisruption() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, dto }: { id: string; dto: UpdateDisruptionRequest }) => updateDisruption(id, dto),
    onSuccess: (saved) => {
      queryClient.setQueryData([...disruptionsQueryKey, saved.id], saved);
      return invalidateDisruptionViews(queryClient);
    },
    onError: (error, { id }) => {
      if (error instanceof DisruptionApiError && error.code === 'DISRUPTION_ALREADY_RESOLVED') {
        void queryClient.invalidateQueries({ queryKey: [...disruptionsQueryKey, id], exact: true });
      }
    },
  });
}

export function useResolveDisruption() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => resolveDisruption(id),
    onSuccess: () => invalidateDisruptionViews(queryClient),
  });
}
