import { useMutation, type UseMutationOptions } from '@tanstack/react-query';
import { loginUser, AuthApiError } from './authApi';
import { useAuthStore } from './useAuthStore';
import type { LoginRequest, LoginResponse } from '../../types/auth';

export interface UseLoginMutationOptions
  extends Omit<UseMutationOptions<LoginResponse, AuthApiError, LoginRequest>, 'mutationFn'> {
  onSuccessNavigate?: () => void;
}

export function useLoginMutation(options?: UseLoginMutationOptions) {
  const setAuth = useAuthStore((state) => state.setAuth);

  return useMutation<LoginResponse, AuthApiError, LoginRequest>({
    mutationFn: loginUser,
    ...options,
    onSuccess: (...args) => {
      const data = args[0];
      setAuth(data.token, data.user);
      if (options?.onSuccessNavigate) {
        options.onSuccessNavigate();
      }
      if (options?.onSuccess) {
        (options.onSuccess as Function)(...args);
      }
    },
  });
}
