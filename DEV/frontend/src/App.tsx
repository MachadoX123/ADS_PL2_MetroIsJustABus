import React, { useEffect } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Register } from './pages/Register';
import { Login } from './pages/Login';
import { Navbar } from './components/Navbar';
import { TicketCatalogue } from './pages/TicketCatalogue';
import { TicketCheckout } from './pages/TicketCheckout';
import { MyTickets } from './pages/MyTickets';
import { StaffDashboard } from './pages/StaffDashboard';
import { NotFound } from './pages/NotFound';
import { RequirePassenger } from './features/ticketing/components/RequirePassenger';
import { RequireStaff } from './features/auth/components/RequireStaff';
import { RequireAuth } from './features/auth/components/RequireAuth';
import { useAuthStore } from './features/auth/useAuthStore';
import { validateSession } from './features/auth/authApi';
import { LinesList } from './features/network/LinesList';
import { LineDetail } from './features/network/LineDetail';
import { StopsList } from './features/network/StopsList';
import { StopDetail } from './features/network/StopDetail';
import { LineSchedules } from './features/network/LineSchedules';
import { ProtectedRoute } from './components/ProtectedRoute';
import { DisruptionsList } from './features/disruption/DisruptionsList';
import { DisruptionForm } from './features/disruption/DisruptionForm';
import { DisruptionDetail } from './features/disruption/DisruptionDetail';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

export function App() {
  const token = useAuthStore((state) => state.token);
  const setAuth = useAuthStore((state) => state.setAuth);
  const logout = useAuthStore((state) => state.logout);

  useEffect(() => {
    if (token) {
      validateSession(token)
        .then((user) => {
          setAuth(token, user);
        })
        .catch(() => {
          logout();
          queryClient.clear();
        });
    }
  }, [token, setAuth, logout]);

  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <div className="min-h-screen bg-gray-50 flex flex-col">
          <Navbar />
          <main className="flex-1">
            <Routes>
              <Route path="/" element={<Navigate to="/lines" replace />} />
              <Route path="/register" element={<Register />} />
              <Route path="/login" element={<Login />} />
              <Route path="/tickets/catalogue" element={<TicketCatalogue />} />
              <Route path="/tickets/checkout/:ticketTypeId" element={<RequirePassenger><TicketCheckout /></RequirePassenger>} />
              <Route path="/tickets" element={<RequirePassenger><MyTickets /></RequirePassenger>} />
              <Route
                path="/dashboard"
                element={
                  <RequireAuth>
                    <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center p-4">
                      <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center max-w-md w-full">
                        <h1 className="text-2xl font-bold text-gray-900">Passenger Dashboard</h1>
                        <p className="text-gray-600 mt-2">Welcome to MetroIsJustABus</p>
                      </div>
                    </div>
                  </RequireAuth>
                }
              />
              <Route path="/staff" element={<RequireStaff><StaffDashboard /></RequireStaff>} />
              <Route element={<ProtectedRoute />}>
                <Route path="/staff/disruptions" element={<DisruptionsList />} />
                <Route path="/staff/disruptions/new" element={<DisruptionForm />} />
                <Route path="/staff/disruptions/:id" element={<DisruptionDetail />} />
              </Route>
              <Route path="/staff/*" element={<RequireStaff><StaffDashboard /></RequireStaff>} />
              <Route path="/lines" element={<LinesList />} />
              <Route path="/lines/:lineId" element={<LineDetail />} />
              <Route path="/lines/:lineId/schedules/:scheduleId" element={<LineSchedules />} />
              <Route path="/stops" element={<StopsList />} />
              <Route path="/stops/:stopId" element={<StopDetail />} />
              <Route path="*" element={<NotFound />} />
            </Routes>
          </main>
        </div>
      </BrowserRouter>
    </QueryClientProvider>
  );
}
