import React from 'react';
import { useAllStops } from './useStopsApi';
import type { StopSummary } from '../../types/network';

export function StopsList() {
  const { data: stops, isLoading, isError, error } = useAllStops();

  if (isLoading) {
    return (
      <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center bg-gray-50 p-6">
        <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200">
          <p className="text-gray-600">Loading stops...</p>
        </div>
      </div>
    );
  }

  if (isError) {
    return (
      <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center bg-gray-50 p-6">
        <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200">
          <h2 className="text-xl font-bold text-red-600 mb-4">Error Loading Stops</h2>
          <p className="text-gray-600">{error?.message || 'An unexpected error occurred'}</p>
        </div>
      </div>
    );
  }

  if (!stops || stops.length === 0) {
    return (
      <div className="min-h-[calc(100vh-4rem)] bg-gray-50 p-6">
        <div className="max-w-4xl mx-auto">
          <nav className="mb-6">
            <a href="/dashboard" className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> Back to Dashboard
            </a>
          </nav>
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
            <div className="w-16 h-16 bg-gray-100 rounded-full flex items-center justify-center mx-auto mb-6">
              <span className="text-3xl">📍</span>
            </div>
            <h2 className="text-xl font-bold text-gray-900 mb-4">No Fake Metro Stops Available</h2>
            <p className="text-gray-600">
              There are currently no Fake Metro stops configured in the system. 
              Please check back later or contact support.
            </p>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 p-6">
      <div className="max-w-4xl mx-auto">
        <nav className="mb-6">
          <a href="/dashboard" className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
            <span>←</span> Back to Dashboard
          </a>
        </nav>
        <h1 className="text-3xl font-bold text-gray-900 mb-6">Fake Metro Stops</h1>
        <p className="text-gray-600 mb-8">
          Browse all available Fake Metro stops in the MetroIsJustABus network.
        </p>
        
        <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
          <div className="p-6">
            <div className="space-y-4">
              {stops.map((stop) => (
                <StopCard key={stop.id} stop={stop} />
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function StopCard({ stop }: { stop: StopSummary }) {
  return (
    <div className="p-4 border border-gray-100 rounded-lg hover:bg-gray-50 transition-colors">
      <div className="flex items-center justify-between">
        <div className="flex-1">
          <h3 className="text-lg font-semibold text-gray-900">{stop.name}</h3>
          {stop.description && (
            <p className="text-sm text-gray-500 mt-1">{stop.description}</p>
          )}
          <div className="mt-2 flex items-center gap-4 text-sm text-gray-500">
            <span>Lat: {stop.latitude.toFixed(6)}</span>
            <span>Lon: {stop.longitude.toFixed(6)}</span>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <a
            href={`/stops/${stop.id}`}
            className="px-4 py-2 bg-blue-600 text-white text-sm rounded-lg hover:bg-blue-700 transition-colors"
          >
            View Details
          </a>
        </div>
      </div>
    </div>
  );
}
