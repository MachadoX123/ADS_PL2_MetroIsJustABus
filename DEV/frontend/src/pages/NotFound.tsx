import React from 'react';
import { Link } from 'react-router-dom';

/**
 * Generic 404 page used for unknown routes and to hide restricted staff routes
 * from unauthorized visitors without disclosing route existence (RF-017).
 */
export function NotFound() {
  return (
    <div
      className="min-h-[calc(100vh-4rem)] flex items-center justify-center bg-gray-50 px-4 py-12"
      data-testid="not-found-page"
    >
      <div className="max-w-md w-full bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center space-y-4">
        <p className="text-4xl font-bold text-gray-900">404</p>
        <h1 className="text-xl font-semibold text-gray-900">Page Not Found</h1>
        <p className="text-sm text-gray-600">
          The page you are looking for does not exist or has been moved.
        </p>
        <div className="pt-2">
          <Link
            to="/"
            className="inline-block px-4 py-2 bg-blue-600 text-white text-sm font-medium rounded-lg hover:bg-blue-700 transition-colors"
          >
            Back to Timetables &amp; Lines
          </Link>
        </div>
      </div>
    </div>
  );
}
