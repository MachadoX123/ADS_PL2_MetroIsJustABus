import React from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { registerFormSchema, type RegisterFormData } from './registerSchema';
import { useRegisterMutation } from './useRegisterMutation';
import { Input } from '../../components/ui/input';
import { Button } from '../../components/ui/button';
import { Label } from '../../components/ui/label';
import { Alert, AlertDescription } from '../../components/ui/alert';

export interface RegisterFormProps {
  onSuccessNavigate?: () => void;
}

export function RegisterForm({ onSuccessNavigate }: RegisterFormProps) {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<RegisterFormData>({
    resolver: zodResolver(registerFormSchema),
    mode: 'onTouched',
    defaultValues: {
      name: '',
      email: '',
      password: '',
    },
  });

  const mutation = useRegisterMutation({
    onSuccessNavigate,
  });

  const onSubmit = (data: RegisterFormData) => {
    mutation.mutate({
      email: data.email,
      password: data.password,
      name: data.name?.trim() ? data.name.trim() : undefined,
    });
  };

  const getApiErrorMessage = () => {
    if (!mutation.error) return null;
    if (mutation.error.code === 'EMAIL_ALREADY_EXISTS') {
      return 'An account with this email address already exists.';
    }
    return mutation.error.message || 'Registration failed. Please check your data and try again.';
  };

  return (
    <form
      onSubmit={handleSubmit(onSubmit)}
      className="space-y-4 w-full"
      noValidate
      aria-label="Registration form"
    >
      {mutation.isError && (
        <Alert variant="destructive" data-testid="api-error-alert">
          <AlertDescription>{getApiErrorMessage()}</AlertDescription>
        </Alert>
      )}

      <div className="space-y-1">
        <Label htmlFor="name">Full Name (optional)</Label>
        <Input
          id="name"
          type="text"
          autoComplete="name"
          placeholder="e.g. Carlos Mendes"
          error={!!errors.name}
          aria-invalid={!!errors.name}
          {...register('name')}
        />
        {errors.name && (
          <p role="alert" className="text-xs text-red-600 font-medium">
            {errors.name.message}
          </p>
        )}
      </div>

      <div className="space-y-1">
        <Label htmlFor="email">Email address</Label>
        <Input
          id="email"
          type="email"
          autoComplete="email"
          placeholder="carlos.mendes@example.com"
          error={!!errors.email}
          aria-invalid={!!errors.email}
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
          autoComplete="new-password"
          placeholder="At least 8 characters"
          error={!!errors.password}
          aria-invalid={!!errors.password}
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
        className="w-full mt-2"
        disabled={mutation.isPending}
        data-testid="register-submit-button"
      >
        {mutation.isPending ? 'Creating account...' : 'Create Account'}
      </Button>
    </form>
  );
}
