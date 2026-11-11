import { useMutation, type UseMutationOptions } from '@tanstack/react-query';
import { registerUser, AuthApiError } from './authApi';
import { useAuthStore } from './useAuthStore';
import type { RegisterRequest, RegisterResponse } from '../../types/auth';

export interface UseRegisterMutationOptions
  extends Omit<UseMutationOptions<RegisterResponse, AuthApiError, RegisterRequest>, 'mutationFn'> {
  onSuccessNavigate?: () => void;
}

export function useRegisterMutation(options?: UseRegisterMutationOptions) {
  const setAuth = useAuthStore((state) => state.setAuth);

  return useMutation<RegisterResponse, AuthApiError, RegisterRequest>({
    mutationFn: registerUser,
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
