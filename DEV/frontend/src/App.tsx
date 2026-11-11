import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Register } from './pages/Register';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<Navigate to="/register" replace />} />
          <Route path="/register" element={<Register />} />
          <Route
            path="/dashboard"
            element={
              <div className="min-h-screen flex items-center justify-center bg-gray-50">
                <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
                  <h1 className="text-2xl font-bold text-gray-900">Passenger Dashboard</h1>
                  <p className="text-gray-600 mt-2">Welcome to MetroIsJustABus</p>
                </div>
              </div>
            }
          />
          <Route
            path="/lines"
            element={
              <div className="min-h-screen flex items-center justify-center bg-gray-50">
                <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
                  <h1 className="text-2xl font-bold text-gray-900">Public Timetables &amp; Lines</h1>
                  <p className="text-gray-600 mt-2">Public transit schedule viewable without authentication</p>
                </div>
              </div>
            }
          />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  );
}
