import React from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { loginFormSchema, type LoginFormData } from './loginSchema';
import { useLoginMutation } from './useLoginMutation';
import { Input } from '../../components/ui/input';
import { Button } from '../../components/ui/button';
import { Label } from '../../components/ui/label';
import { Alert, AlertDescription } from '../../components/ui/alert';

export interface LoginFormProps {
  onSuccessNavigate?: () => void;
}

export function LoginForm({ onSuccessNavigate }: LoginFormProps) {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginFormData>({
    resolver: zodResolver(loginFormSchema),
    mode: 'onTouched',
    defaultValues: {
      email: '',
      password: '',
    },
  });

  const mutation = useLoginMutation({
    onSuccessNavigate,
  });

  const onSubmit = (data: LoginFormData) => {
    mutation.mutate({
      email: data.email,
      password: data.password,
    });
  };

  const getApiErrorMessage = () => {
    if (!mutation.error) return null;
    if (mutation.error.code === 'INVALID_CREDENTIALS') {
      return 'Invalid email or password';
    }
    return mutation.error.message || 'Login failed. Please verify your credentials and try again.';
  };

  return (
    <form
      onSubmit={handleSubmit(onSubmit)}
      className="space-y-4 w-full"
      noValidate
      aria-label="Login form"
      data-testid="login-form"
    >
      {mutation.isError && (
        <Alert variant="destructive" data-testid="api-error-alert">
          <AlertDescription>{getApiErrorMessage()}</AlertDescription>
        </Alert>
      )}

      <div className="space-y-1">
        <Label htmlFor="email">Email address</Label>
        <Input
          id="email"
          type="email"
          autoComplete="email"
          placeholder="passenger@example.com"
          required
          aria-required="true"
          error={!!errors.email}
          aria-invalid={!!errors.email}
          data-testid="email-input"
          {...register('email')}
        />
        {errors.email && (
          <p role="alert" className="text-xs text-red-600 font-medium">
            {errors.email.message}
          </p>
        )}
      </div>

      <div className="space-y-1">
        <Label htmlFor="password">Password</Label>
        <Input
          id="password"
          type="password"
          autoComplete="current-password"
          placeholder="••••••••"
          required
          aria-required="true"
          error={!!errors.password}
          aria-invalid={!!errors.password}
          data-testid="password-input"
          {...register('password')}
        />
        {errors.password && (
          <p role="alert" className="text-xs text-red-600 font-medium">
            {errors.password.message}
          </p>
        )}
      </div>

      <Button
        type="submit"
        className="w-full"
        disabled={mutation.isPending}
        data-testid="login-submit-button"
      >
        {mutation.isPending ? 'Signing in...' : 'Sign in'}
      </Button>
    </form>
  );
}
