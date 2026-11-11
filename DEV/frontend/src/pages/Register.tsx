import React from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { RegisterForm } from '../features/auth/RegisterForm';
import { useAuthStore } from '../features/auth/useAuthStore';
import { Alert, AlertDescription } from '../components/ui/alert';

export function Register() {
  const navigate = useNavigate();
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  const user = useAuthStore((state) => state.user);

  if (isAuthenticated && user) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-gray-50 px-4 py-12">
        <div className="max-w-md w-full bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center space-y-4">
          <Alert variant="success">
            <AlertDescription>
              You are already signed in as <strong>{user.email}</strong>.
            </AlertDescription>
          </Alert>
          <div className="pt-2">
            <button
              onClick={() => navigate('/dashboard')}
              className="text-sm text-blue-600 hover:underline font-medium cursor-pointer"
            >
              Go to Dashboard &rarr;
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex items-center justify-center bg-gray-50 px-4 py-12 sm:px-6 lg:px-8">
      <div className="max-w-md w-full space-y-6 bg-white p-8 rounded-xl shadow-sm border border-gray-200">
        <div className="text-center space-y-2">
          <h1 className="text-2xl font-bold tracking-tight text-gray-900">
            MetroIsJustABus
          </h1>
          <p className="text-sm text-gray-600">
            Create an account to purchase tickets and manage transit passes.
          </p>
        </div>

        <RegisterForm onSuccessNavigate={() => navigate('/dashboard')} />

        <div className="text-center text-xs text-gray-500 pt-2 space-y-1">
          <p>
            Already have an account?{' '}
            <Link to="/login" className="text-blue-600 hover:underline font-medium">
              Sign in
            </Link>
          </p>
          <p>
            <Link to="/lines" className="text-gray-500 hover:underline">
              View public timetables &amp; lines without an account
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
