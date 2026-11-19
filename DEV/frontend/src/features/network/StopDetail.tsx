import React from 'react';
import { useParams } from 'react-router-dom';
import { useStopById } from './useStopsApi';
import { useLineIdsByStopId } from './useStopsApi';
import type { Stop } from '../../types/network';

export function StopDetail() {
  const { stopId } = useParams<{ stopId?: string }>();
  
  const { data: stop, isLoading: isStopLoading, isError: isStopError, error: stopError } = useStopById(stopId);
  const { data: lineIds, isLoading: isLineIdsLoading } = useLineIdsByStopId(stopId);

  if (isStopLoading) {
    return (
      <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center p-4">
        <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200">
          <p className="text-gray-600">Loading stop details...</p>
        </div>
      </div>
    );
  }

  if (isStopError || !stop) {
    return (
      <div className="min-h-[calc(100vh-4rem)] p-6">
        <div className="max-w-4xl mx-auto">
          <nav className="mb-6">
            <a href="/stops" className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> Back to Stops
            </a>
          </nav>
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
            <div className="w-16 h-16 bg-red-50 rounded-full flex items-center justify-center mx-auto mb-6">
              <span className="text-3xl">⚠️</span>
            </div>
            <h2 className="text-xl font-bold text-red-600 mb-4">Stop Not Found</h2>
            <p className="text-gray-600">
              {stopError?.message || 'The requested Fake Metro stop does not exist or has been removed.'}
            </p>
            <div className="mt-6">
              <a href="/stops" className="inline-block px-6 py-3 bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors">
                Browse All Stops
              </a>
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] p-6">
      <div className="max-w-4xl mx-auto">
        <nav className="mb-6">
          <a href="/stops" className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
            <span>←</span> Back to Stops
          </a>
        </nav>

        <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
          <div className="p-6">
            <StopHeader stop={stop} />
            <StopLines lineIds={lineIds} isLoading={isLineIdsLoading} />
            <StopLocation stop={stop} />
          </div>
        </div>
      </div>
    </div>
  );
}

function StopHeader({ stop }: { stop: Stop }) {
  return (
    <div className="mb-8">
      <h1 className="text-3xl font-bold text-gray-900 mb-4">{stop.name}</h1>
      {stop.description && (
        <p className="text-gray-600 text-lg">{stop.description}</p>
      )}
    </div>
  );
}

function StopLines({ lineIds, isLoading }: { lineIds: string[] | undefined; isLoading: boolean }) {
  if (isLoading) {
    return (
      <div className="mb-8 p-4 bg-gray-50 rounded-lg border border-gray-200">
        <p className="text-gray-500">Loading serving lines...</p>
      </div>
    );
  }

  if (!lineIds || lineIds.length === 0) {
    return (
      <div className="mb-8 p-4 bg-yellow-50 rounded-lg border border-yellow-200">
        <p className="text-yellow-800 text-center">
          ⚠️ This stop is not currently served by any lines.
        </p>
      </div>
    );
  }

  return (
    <div className="mb-8">
      <h2 className="text-xl font-bold text-gray-900 mb-4">Serving Lines</h2>
      <div className="flex flex-wrap gap-2">
        {lineIds.map((lineId) => (
          <a
            key={lineId}
            href={`/lines/${lineId}`}
            className="px-4 py-2 bg-blue-100 text-blue-800 rounded-lg hover:bg-blue-200 transition-colors"
          >
            View Line {lineId.slice(0, 8)}...
          </a>
        ))}
      </div>
    </div>
  );
}

function StopLocation({ stop }: { stop: Stop }) {
  return (
    <div>
      <h2 className="text-xl font-bold text-gray-900 mb-4">Location</h2>
      <div className="bg-gray-50 rounded-lg p-4">
        <div className="grid grid-cols-2 gap-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Latitude</label>
            <p className="text-gray-900">{stop.latitude.toFixed(6)}</p>
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Longitude</label>
            <p className="text-gray-900">{stop.longitude.toFixed(6)}</p>
          </div>
        </div>
        <div className="mt-4">
          <iframe
            src={`https://maps.google.com/maps?q=${stop.latitude},${stop.longitude}&z=15&output=embed`}
            className="w-full h-64 rounded-lg border border-gray-200"
            loading="lazy"
            referrerPolicy="no-referrer-when-downgrade"
            title={`Location of ${stop.name}`}
          />
        </div>
      </div>
    </div>
  );
}
