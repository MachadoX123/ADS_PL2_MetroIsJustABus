import { useQuery, type QueryClient } from '@tanstack/react-query';
import {
  getAllLines,
  getAllLinesWithDetails,
  getLineById,
  getLineByIdSummary,
  searchLinesByName,
  NetworkApiError,
} from './networkApi';
import type { Line, LineSummary } from '../../types/network';

// Query keys
export const linesQueryKeys = {
  all: ['lines'] as const,
  allWithDetails: ['lines', 'withDetails'] as const,
  byId: (id: string) => ['lines', id] as const,
  byIdSummary: (id: string) => ['lines', id, 'summary'] as const,
  search: (name: string) => ['lines', 'search', name] as const,
};

export function useAllLines() {
  return useQuery<LineSummary[], NetworkApiError>({
    queryKey: linesQueryKeys.all,
    queryFn: getAllLines,
  });
}

export function useAllLinesWithDetails() {
  return useQuery<Line[], NetworkApiError>({
    queryKey: linesQueryKeys.allWithDetails,
    queryFn: getAllLinesWithDetails,
  });
}

export function useLineById(id: string | undefined) {
  return useQuery<Line, NetworkApiError>({
    queryKey: linesQueryKeys.byId(id || ''),
    queryFn: () => getLineById(id || ''),
    enabled: !!id,
  });
}

export function useLineByIdSummary(id: string | undefined) {
  return useQuery<LineSummary, NetworkApiError>({
    queryKey: linesQueryKeys.byIdSummary(id || ''),
    queryFn: () => getLineByIdSummary(id || ''),
    enabled: !!id,
  });
}

export function useSearchLines(name: string) {
  return useQuery<LineSummary[], NetworkApiError>({
    queryKey: linesQueryKeys.search(name),
    queryFn: () => searchLinesByName(name),
    enabled: name.length > 0,
  });
}

export function usePrefetchLines(queryClient: QueryClient) {
  return {
    prefetchAll: () => queryClient.prefetchQuery({
      queryKey: linesQueryKeys.all,
      queryFn: getAllLines,
    }),
    prefetchById: (id: string) => queryClient.prefetchQuery({
      queryKey: linesQueryKeys.byId(id),
      queryFn: () => getLineById(id),
    }),
  };
}
