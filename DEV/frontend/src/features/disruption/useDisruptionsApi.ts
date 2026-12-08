import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import type { DisruptionStatus, CreateDisruptionRequest, UpdateDisruptionRequest } from '../../types/disruption';
import {
  getDisruptions,
  getDisruption,
  getDisruptionHistory,
  createDisruption,
  updateDisruption,
  resolveDisruption,
} from './disruptionApi';

export function useDisruptions(status?: DisruptionStatus) {
  return useQuery({
    queryKey: ['disruptions', status ?? 'all'],
    queryFn: () => getDisruptions(status),
  });
}

export function useDisruption(id: string) {
  return useQuery({
    queryKey: ['disruptions', id],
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
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['disruptions'] });
      queryClient.invalidateQueries({ queryKey: ['staff', 'history', 'disruptions'] });
    },
  });
}

export function useUpdateDisruption() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, dto }: { id: string; dto: UpdateDisruptionRequest }) => updateDisruption(id, dto),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['disruptions'] });
      queryClient.invalidateQueries({ queryKey: ['staff', 'history', 'disruptions'] });
    },
  });
}

export function useResolveDisruption() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => resolveDisruption(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['disruptions'] });
      queryClient.invalidateQueries({ queryKey: ['staff', 'history', 'disruptions'] });
    },
  });
}
