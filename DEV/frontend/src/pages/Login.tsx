import React from 'react';
import { useNavigate, useLocation, Link } from 'react-router-dom';
import { LoginForm } from '../features/auth/LoginForm';
import { useAuthStore } from '../features/auth/useAuthStore';
import { Alert, AlertDescription } from '../components/ui/alert';

export function Login() {
  const navigate = useNavigate();
  const location = useLocation();
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  const user = useAuthStore((state) => state.user);
  const roleDefaultTarget = (role?: string) => (role === 'staff' ? '/staff' : '/dashboard');

  if (isAuthenticated && user) {
    const target = roleDefaultTarget(user.role);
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
              onClick={() => navigate(target)}
              className="text-sm text-blue-600 hover:underline font-medium cursor-pointer"
            >
              {user.role === 'staff' ? 'Go to Staff Area →' : 'Go to Dashboard →'}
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
            Sign in to access your transit tickets, passes, and subscriptions.
          </p>
        </div>

        <LoginForm
          onSuccessNavigate={() => {
            const from = (location.state as { from?: string } | null)?.from;
            const signedInRole = useAuthStore.getState().user?.role;
            navigate(from || roleDefaultTarget(signedInRole));
          }}
        />

        <div className="text-center text-xs text-gray-500 pt-2 space-y-1">
          <p>
            Don't have an account yet?{' '}
            <Link to="/register" className="text-blue-600 hover:underline font-medium">
              Create an account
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
