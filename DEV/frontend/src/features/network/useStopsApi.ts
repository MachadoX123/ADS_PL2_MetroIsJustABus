import { useQuery, type QueryClient } from '@tanstack/react-query';
import {
  getAllStops,
  getAllStopsWithDetails,
  getStopById,
  getStopsByLineId,
  getLineIdsByStopId,
  searchStopsByName,
  NetworkApiError,
} from './networkApi';
import type { Stop, StopSummary } from '../../types/network';

// Query keys
export const stopsQueryKeys = {
  all: ['stops'] as const,
  allWithDetails: ['stops', 'withDetails'] as const,
  byId: (id: string) => ['stops', id] as const,
  byLineId: (lineId: string) => ['stops', 'byLine', lineId] as const,
  lineIdsByStop: (stopId: string) => ['stops', stopId, 'lines'] as const,
  search: (name: string) => ['stops', 'search', name] as const,
};

export function useAllStops() {
  return useQuery<StopSummary[], NetworkApiError>({
    queryKey: stopsQueryKeys.all,
    queryFn: getAllStops,
  });
}

export function useAllStopsWithDetails() {
  return useQuery<Stop[], NetworkApiError>({
    queryKey: stopsQueryKeys.allWithDetails,
    queryFn: getAllStopsWithDetails,
  });
}

export function useStopById(id: string | undefined) {
  return useQuery<Stop, NetworkApiError>({
    queryKey: stopsQueryKeys.byId(id || ''),
    queryFn: () => getStopById(id || ''),
    enabled: !!id,
  });
}

export function useStopsByLineId(lineId: string | undefined) {
  return useQuery<Stop[], NetworkApiError>({
    queryKey: stopsQueryKeys.byLineId(lineId || ''),
    queryFn: () => getStopsByLineId(lineId || ''),
    enabled: !!lineId,
  });
}

export function useLineIdsByStopId(stopId: string | undefined) {
  return useQuery<string[], NetworkApiError>({
    queryKey: stopsQueryKeys.lineIdsByStop(stopId || ''),
    queryFn: () => getLineIdsByStopId(stopId || ''),
    enabled: !!stopId,
  });
}

export function useSearchStops(name: string) {
  return useQuery<StopSummary[], NetworkApiError>({
    queryKey: stopsQueryKeys.search(name),
    queryFn: () => searchStopsByName(name),
    enabled: name.length > 0,
  });
}

export function usePrefetchStops(queryClient: QueryClient) {
  return {
    prefetchAll: () => queryClient.prefetchQuery({
      queryKey: stopsQueryKeys.all,
      queryFn: getAllStops,
    }),
    prefetchById: (id: string) => queryClient.prefetchQuery({
      queryKey: stopsQueryKeys.byId(id),
      queryFn: () => getStopById(id),
    }),
    prefetchByLineId: (lineId: string) => queryClient.prefetchQuery({
      queryKey: stopsQueryKeys.byLineId(lineId),
      queryFn: () => getStopsByLineId(lineId),
    }),
  };
}
