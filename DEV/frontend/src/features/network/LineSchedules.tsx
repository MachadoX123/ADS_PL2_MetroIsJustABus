import React from 'react';
import { useParams, Link } from 'react-router-dom';
import { useSchedulesByLineIdWithDetails } from './useSchedulesApi';
import type { Schedule } from '../../types/network';
import { OperationalStateBadge } from '../disruption/OperationalStateBadge';
import { ActiveDisruptionsBanner } from '../disruption/ActiveDisruptionsBanner';

interface LineSchedulesProps {
  lineId?: string;
  lineName?: string;
}

export function LineSchedules({ lineId, lineName }: LineSchedulesProps) {
  const { lineId: routeLineId, scheduleId } = useParams<{ lineId?: string; scheduleId?: string }>();
  const actualLineId = lineId || routeLineId || '';
  const { data: schedules, isLoading, isError, error } = useSchedulesByLineIdWithDetails(actualLineId);

  if (isLoading) {
    return (
      <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center p-4">
        <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200">
          <p className="text-gray-600">Loading schedules...</p>
        </div>
      </div>
    );
  }

  if (isError) {
    return (
      <div className="min-h-[calc(100vh-4rem)] p-6">
        <div className="max-w-4xl mx-auto">
          <nav className="mb-6">
            <Link to={`/lines/${actualLineId}`} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> Back to Line Details
            </Link>
          </nav>
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
            <div className="w-16 h-16 bg-red-50 rounded-full flex items-center justify-center mx-auto mb-6">
              <span className="text-3xl">⚠️</span>
            </div>
            <h2 className="text-xl font-bold text-red-600 mb-4">Error Loading Schedules</h2>
            <p className="text-gray-600">{error?.message || 'An unexpected error occurred while loading schedules.'}</p>
          </div>
        </div>
      </div>
    );
  }

  if (!schedules || schedules.length === 0) {
    return (
      <div className="min-h-[calc(100vh-4rem)] p-6">
        <div className="max-w-4xl mx-auto">
          <nav className="mb-6">
            <Link to={`/lines/${actualLineId}`} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> Back to Line Details
            </Link>
          </nav>
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
            <div className="w-16 h-16 bg-gray-100 rounded-full flex items-center justify-center mx-auto mb-6">
              <span className="text-3xl">📅</span>
            </div>
            <h2 className="text-xl font-bold text-gray-900 mb-4">No Schedules Available</h2>
            <p className="text-gray-600">
              {lineName ? `Line "${lineName}" has no schedules configured.` : 'No schedules available for this line.'}
            </p>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] p-6">
      <div className="max-w-6xl mx-auto">
        <nav className="mb-6">
          <Link to={`/lines/${actualLineId}`} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
            <span>←</span> Back to Line Details
          </Link>
        </nav>

        <ActiveDisruptionsBanner />

        <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
          <div className="p-6">
            <h1 className="text-3xl font-bold text-gray-900 mb-2">
              Schedules for {lineName || `this line`}
            </h1>
            <p className="text-gray-600 mb-8">
              View all schedules and planned trips for this line.
            </p>

            <div className="space-y-6">
              {schedules.map((schedule) => (
                <ScheduleCard key={schedule.id} schedule={schedule} />
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function ScheduleCard({ schedule }: { schedule: Schedule }) {
  return (
    <div className="p-6 bg-gray-50 rounded-xl border border-gray-100">
      <div className="flex items-center justify-between mb-4">
        <div className="flex-1">
          <div className="flex items-center gap-3">
            <h2 className="text-xl font-bold text-gray-900">{schedule.name}</h2>
            {schedule.operationalState && schedule.operationalState !== 'NORMAL' && (
              <OperationalStateBadge state={schedule.operationalState} />
            )}
          </div>
          <div className="flex items-center gap-4 mt-2">
            <span className="px-3 py-1 bg-blue-100 text-blue-800 text-sm rounded-full">
              {schedule.dayOfWeek}
            </span>
            <span className="px-3 py-1 bg-purple-100 text-purple-800 text-sm rounded-full">
              {schedule.operationalCondition}
            </span>
            {!schedule.isActive && (
              <span className="px-3 py-1 bg-gray-100 text-gray-600 text-sm rounded-full">
                Inactive
              </span>
            )}
          </div>
        </div>
      </div>

      <div className="mt-6">
        <h3 className="text-lg font-semibold text-gray-900 mb-4">Planned Trips</h3>
        
        {schedule.plannedTrips && schedule.plannedTrips.length > 0 ? (
          <div className="space-y-3">
            {schedule.plannedTrips.map((trip) => (
              <PlannedTripCard key={trip.id} trip={trip} />
            ))}
          </div>
        ) : (
          <p className="text-gray-500">No planned trips for this schedule.</p>
        )}
      </div>
    </div>
  );
}

function PlannedTripCard({ trip }: { trip: any }) {
  return (
    <div className="p-4 bg-white rounded-lg border border-gray-200">
      <div className="flex items-center justify-between">
        <div className="flex-1">
          <div className="flex items-center gap-3">
            <h4 className="font-semibold text-gray-900">
              Trip #{trip.tripNumber} ({trip.direction})
            </h4>
            {trip.operationalState && trip.operationalState !== 'NORMAL' && (
              <OperationalStateBadge state={trip.operationalState} />
            )}
          </div>
          <p className="text-sm text-gray-500">
            Capacity: {trip.capacity} passengers
          </p>
        </div>
        
        {trip.dailyOccurrences && trip.dailyOccurrences.length > 0 && (
          <div className="ml-6">
            <span className="text-sm text-gray-500">
              Stops: {trip.dailyOccurrences.length} | Duration: {calculateDuration(trip.dailyOccurrences)}
            </span>
          </div>
        )}
      </div>

      {trip.dailyOccurrences && trip.dailyOccurrences.length > 0 && (
        <div className="mt-4 pt-4 border-t border-gray-100">
          <h5 className="text-sm font-medium text-gray-700 mb-2">Stop Times</h5>
          <div className="grid grid-cols-2 gap-2 text-sm">
            {trip.dailyOccurrences.slice(0, 5).map((occurrence: any, index: number) => (
              <div key={index} className="flex items-center gap-2">
                <span className="w-2 h-2 bg-blue-600 rounded-full"></span>
                <span className="text-gray-600">{occurrence.stopName}</span>
                <span className="text-gray-900 font-medium">{occurrence.expectedTime}</span>
                {occurrence.operationalState && occurrence.operationalState !== 'NORMAL' && (
                  <OperationalStateBadge state={occurrence.operationalState} />
                )}
              </div>
            ))}
            {trip.dailyOccurrences.length > 5 && (
              <p className="text-xs text-gray-500 mt-1">
                +{trip.dailyOccurrences.length - 5} more stops
              </p>
            )}
          </div>
        </div>
      )}
    </div>
  );
}

function calculateDuration(dailyOccurrences: any[]): string {
  if (dailyOccurrences.length < 2) return 'N/A';
  
  const firstTime = dailyOccurrences[0].expectedTime;
  const lastTime = dailyOccurrences[dailyOccurrences.length - 1].expectedTime;
  
  // Simple duration calculation (would need proper time parsing in real implementation)
  return `${firstTime} - ${lastTime}`;
}
