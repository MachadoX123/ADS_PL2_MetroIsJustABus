import React from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { useLineById } from './useLinesApi';
import { useStopsByLineId } from './useStopsApi';
import { useSchedulesByLineId } from './useSchedulesApi';
import type { Line } from '../../types/network';
import { OperationalStateBadge } from '../disruption/OperationalStateBadge';
import { ActiveDisruptionsBanner } from '../disruption/ActiveDisruptionsBanner';

export function LineDetail() {
  const { lineId: paramLineId } = useParams<{ lineId?: string }>();
  const navigate = useNavigate();

  const { data: line, isLoading: isLineLoading, isError: isLineError, error: lineError } = useLineById(paramLineId);
  const { data: stops, isLoading: isStopsLoading } = useStopsByLineId(paramLineId);
  const { data: lineSchedules, isLoading: isSchedulesLoading } = useSchedulesByLineId(paramLineId);

  if (isLineLoading) {
    return (
      <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center p-4">
        <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200">
          <p className="text-gray-600">Loading line details...</p>
        </div>
      </div>
    );
  }

  if (isLineError || !line) {
    return (
      <div className="min-h-[calc(100vh-4rem)] p-6">
        <div className="max-w-4xl mx-auto">
          <nav className="mb-6">
            <Link to="/lines" className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> Back to Lines
            </Link>
          </nav>
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
            <div className="w-16 h-16 bg-red-50 rounded-full flex items-center justify-center mx-auto mb-6">
              <span className="text-3xl">⚠️</span>
            </div>
            <h2 className="text-xl font-bold text-red-600 mb-4">Line Not Found</h2>
            <p className="text-gray-600">
              {lineError?.message || 'The requested Fake Metro line does not exist or has been removed.'}
            </p>
            <div className="mt-6">
              <Link to="/lines" className="inline-block px-6 py-3 bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors">
                Browse All Lines
              </Link>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] p-6">
      <div className="max-w-6xl mx-auto">
        <nav className="mb-6">
          <Link to="/lines" className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
            <span>←</span> Back to Lines
          </Link>
        </nav>

        <ActiveDisruptionsBanner />

        <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
          <div className="p-6">
            <LineHeader line={line} />
            <div className="mt-4 p-4 bg-blue-50 rounded-lg border border-blue-100">
              <p className="text-blue-800 text-sm">
                This line serves <strong>{line.stops?.length || 0} stops</strong> and has <strong>{lineSchedules?.length || 0} schedules</strong>.
              </p>
            </div>
            <LineStops stops={stops} isLoading={isStopsLoading} lineId={line.id} lineName={line.name} onNavigateToStop={(stopId) => navigate(`/stops/${stopId}`, { state: { fromLineId: line.id, fromLineName: line.name } })} />
            <SchedulesList schedules={lineSchedules} isLoading={isSchedulesLoading} lineId={line.id} />
          </div>
        </div>
      </div>
    </div>
  );
}

function LineHeader({ line }: { line: Line }) {
  return (
    <div className="mb-8">
      <div className="flex items-center gap-4 mb-4">
        <h1 className="text-3xl font-bold text-gray-900">{line.name}</h1>
        {line.operationalState && line.operationalState !== 'NORMAL' && (
          <OperationalStateBadge state={line.operationalState} />
        )}
        {!line.isActive && (
          <span className="px-3 py-1 bg-gray-100 text-gray-600 text-sm rounded-full">
            Inactive
          </span>
        )}
      </div>
      {line.description && (
        <p className="text-gray-600 text-lg">{line.description}</p>
      )}
    </div>
  );
}

function LineStops({ stops, isLoading, lineId, lineName, onNavigateToStop }: { stops: any[] | undefined; isLoading: boolean; lineId: string; lineName: string; onNavigateToStop: (stopId: string) => void }) {
  if (isLoading) {
    return (
      <div className="mb-8 p-4 bg-gray-50 rounded-lg border border-gray-200">
        <p className="text-gray-500">Loading stops...</p>
      </div>
    );
  }

  if (!stops || stops.length === 0) {
    return (
      <div className="mb-8 p-4 bg-yellow-50 rounded-lg border border-yellow-200">
        <p className="text-yellow-800 text-center">
          ⚠️ This line has no stops configured yet.
        </p>
      </div>
    );
  }

  return (
    <div className="mb-8">
      <h2 className="text-2xl font-bold text-gray-900 mb-4">Stops</h2>
      <div className="space-y-2">
        {stops.map((stop, index) => (
          <div key={stop.id} className="flex items-center gap-4 p-3 bg-gray-50 rounded-lg">
            <span className="w-8 h-8 bg-blue-600 text-white rounded-full flex items-center justify-center text-sm font-medium">
              {index + 1}
            </span>
            <div className="flex-1">
              <h3 className="font-semibold text-gray-900">{stop.name}</h3>
              {stop.description && (
                <p className="text-sm text-gray-500">{stop.description}</p>
              )}
            </div>
            <button
              onClick={() => onNavigateToStop(stop.id)}
              className="px-3 py-1 bg-gray-100 text-gray-700 text-sm rounded-lg hover:bg-gray-200 cursor-pointer"
            >
              View
            </button>
          </div>
        ))}
      </div>
    </div>
  );
}

function SchedulesList({ schedules, isLoading, lineId }: { schedules: any[] | undefined; isLoading: boolean; lineId: string }) {
  if (isLoading) {
    return (
      <div className="p-4 bg-gray-50 rounded-lg border border-gray-200">
        <p className="text-gray-500">Loading schedules...</p>
      </div>
    );
  }

  if (!schedules || schedules.length === 0) {
    return (
      <div className="p-4 bg-yellow-50 rounded-lg border border-yellow-200">
        <p className="text-yellow-800 text-center">
          ⚠️ This line has no schedules configured yet.
        </p>
      </div>
    );
  }

  return (
    <div>
      <h2 className="text-2xl font-bold text-gray-900 mb-4">Schedules</h2>
      <div className="space-y-3">
        {schedules.map((schedule) => (
          <div key={schedule.id} className="p-4 bg-gray-50 rounded-lg border border-gray-100">
            <div className="flex items-center justify-between">
              <div className="flex-1">
                <h3 className="font-semibold text-gray-900">{schedule.name}</h3>
                <p className="text-sm text-gray-500">
                  {schedule.dayOfWeek} - {schedule.operationalCondition}
                </p>
              </div>
              <Link
                to={`/lines/${lineId}/schedules/${schedule.id}`}
                className="px-3 py-1 bg-blue-600 text-white text-sm rounded-lg hover:bg-blue-700"
              >
                View Trips
              </Link>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
