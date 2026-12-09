import React, { lazy, Suspense, useEffect } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Register } from './pages/Register';
import { Login } from './pages/Login';
import { Navbar } from './components/Navbar';
import { TicketCatalogue } from './pages/TicketCatalogue';
import { TicketCheckout } from './pages/TicketCheckout';
import { MyTickets } from './pages/MyTickets';
import { Dashboard } from './pages/Dashboard';
import { StaffDashboard } from './pages/StaffDashboard';
import { StaffHistory } from './pages/StaffHistory';
import { NotFound } from './pages/NotFound';
import { RequirePassenger } from './features/ticketing/components/RequirePassenger';
import { RequireStaff } from './features/auth/components/RequireStaff';
import { RequireAuth } from './features/auth/components/RequireAuth';
import { useAuthStore } from './features/auth/useAuthStore';
import { AuthApiError, validateSession } from './features/auth/authApi';
import { LinesList } from './features/network/LinesList';
import { LineDetail } from './features/network/LineDetail';
import { StopsList } from './features/network/StopsList';
import { StopDetail } from './features/network/StopDetail';
import { LineSchedules } from './features/network/LineSchedules';
import { DisruptionsList } from './features/disruption/DisruptionsList';
import { DisruptionForm } from './features/disruption/DisruptionForm';
import { DisruptionDetail } from './features/disruption/DisruptionDetail';
import { linesQueryKeys } from './features/network/useLinesApi';
import { stopsQueryKeys } from './features/network/useStopsApi';
import { schedulesQueryKeys } from './features/network/useSchedulesApi';
import { disruptionsQueryKey } from './features/disruption/useDisruptionsApi';
import { Subscriptions } from './pages/Subscriptions';
import { Notifications } from './pages/Notifications';

const StaffNetworkPage = lazy(() => import('./features/staff/network/StaffNetworkPage')
  .then(({ StaffNetworkPage }) => ({ default: StaffNetworkPage })));
const StaffTimetablePage = lazy(() => import('./features/staff/timetable/StaffTimetablePage')
  .then(({ StaffTimetablePage }) => ({ default: StaffTimetablePage })));
const StaffTicketCataloguePage = lazy(() => import('./features/staff/catalogue/StaffTicketCataloguePage')
  .then(({ StaffTicketCataloguePage }) => ({ default: StaffTicketCataloguePage })));
const DisruptionEditPage = lazy(() => import('./features/disruption/DisruptionEditPage')
  .then(({ DisruptionEditPage }) => ({ default: DisruptionEditPage })));
const StaffValidationActivityPage = lazy(() => import('./features/staff/reports/StaffValidationActivityPage')
  .then(({ StaffValidationActivityPage }) => ({ default: StaffValidationActivityPage })));

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

for (const key of [linesQueryKeys.all, stopsQueryKeys.all, schedulesQueryKeys.all, disruptionsQueryKey]) {
  queryClient.setQueryDefaults(key, { refetchOnWindowFocus: true });
}

export function App() {
  const token = useAuthStore((state) => state.token);
  const user = useAuthStore((state) => state.user);
  const setAuth = useAuthStore((state) => state.setAuth);
  const logout = useAuthStore((state) => state.logout);

  useEffect(() => {
    if (!token) return;
    const controller = new AbortController();
    validateSession(token, controller.signal)
      .then((validatedUser) => {
        if (!controller.signal.aborted) {
          setAuth(token, validatedUser);
        }
      })
      .catch((err) => {
        if (controller.signal.aborted) return;
        if (err instanceof AuthApiError && (err.status === 401 || err.status === 403)) {
          logout();
          queryClient.clear();
        }
      });
    return () => controller.abort();
  }, [token, setAuth, logout]);

  // When the authenticated user changes (login as a different account), drop all
  // cached queries so no cross-account data is ever displayed.
  const userId = user?.id;
  useEffect(() => {
    if (userId) {
      queryClient.invalidateQueries();
    }
  }, [userId]);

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
                    <Dashboard />
                  </RequireAuth>
                }
              />
              <Route path="/staff" element={<RequireStaff><StaffDashboard /></RequireStaff>} />
              <Route path="/staff/network" element={
                <RequireStaff>
                  <Suspense fallback={<p role="status" className="p-4 text-sm text-gray-600">Loading network…</p>}>
                    <StaffNetworkPage />
                  </Suspense>
                </RequireStaff>
              } />
              <Route path="/staff/schedules" element={
                <RequireStaff>
                  <Suspense fallback={<p role="status" className="p-4 text-sm text-gray-600">Loading schedules…</p>}>
                    <StaffTimetablePage />
                  </Suspense>
                </RequireStaff>
              } />
              <Route path="/staff/ticket-catalogue" element={
                <RequireStaff>
                  <Suspense fallback={<p role="status" className="p-4 text-sm text-gray-600">Loading ticket catalogue…</p>}>
                    <StaffTicketCataloguePage />
                  </Suspense>
                </RequireStaff>
              } />
              <Route path="/staff/reports" element={
                <RequireStaff>
                  <Suspense fallback={<p role="status" className="p-4 text-sm text-gray-600">Loading validation activity…</p>}>
                    <StaffValidationActivityPage />
                  </Suspense>
                </RequireStaff>
              } />
              <Route path="/staff/history" element={<RequireStaff><StaffHistory /></RequireStaff>} />
              <Route path="/staff/disruptions" element={<RequireStaff><DisruptionsList /></RequireStaff>} />
              <Route path="/staff/disruptions/new" element={<RequireStaff><DisruptionForm /></RequireStaff>} />
              <Route path="/staff/disruptions/:id/edit" element={
                <RequireStaff>
                  <Suspense fallback={<p role="status" className="p-4 text-sm text-gray-600">Loading disruption…</p>}>
                    <DisruptionEditPage />
                  </Suspense>
                </RequireStaff>
              } />
              <Route path="/staff/disruptions/:id" element={<RequireStaff><DisruptionDetail /></RequireStaff>} />
              <Route path="/staff/*" element={<RequireStaff><StaffDashboard /></RequireStaff>} />
              <Route path="/lines" element={<LinesList />} />
              <Route path="/lines/:lineId" element={<LineDetail />} />
              <Route path="/lines/:lineId/schedules/:scheduleId" element={<LineSchedules />} />
              <Route path="/stops" element={<StopsList />} />
              <Route path="/stops/:stopId" element={<StopDetail />} />
              <Route path="/subscriptions" element={<RequirePassenger><Subscriptions /></RequirePassenger>} />
              <Route path="/notifications" element={<RequirePassenger><Notifications /></RequirePassenger>} />
              <Route path="*" element={<NotFound />} />
            </Routes>
          </main>
        </div>
      </BrowserRouter>
    </QueryClientProvider>
  );
}
