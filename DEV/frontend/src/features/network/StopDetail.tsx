import React from 'react';
import { useParams, useLocation, Link } from 'react-router-dom';
import { useStopById, useLineIdsByStopId } from './useStopsApi';
import { useAllLines } from './useLinesApi';
import type { Stop } from '../../types/network';
import { OperationalStateBadge } from '../disruption/OperationalStateBadge';
import { ActiveDisruptionsBanner } from '../disruption/ActiveDisruptionsBanner';

interface StopLocationState {
  fromLineId?: string;
  fromLineName?: string;
}

export function StopDetail() {
  const { stopId } = useParams<{ stopId?: string }>();
  const location = useLocation();
  const state = (location.state as StopLocationState) || {};
  const { fromLineId, fromLineName } = state;

  const { data: stop, isLoading: isStopLoading, isError: isStopError, error: stopError } = useStopById(stopId);
  const { data: lineIds, isLoading: isLineIdsLoading } = useLineIdsByStopId(stopId);
  const { data: allLines } = useAllLines();

  const backTo = fromLineId ? `/lines/${fromLineId}` : '/stops';
  const backLabel = fromLineName ? `Back to ${fromLineName}` : 'Back to Stops';

  // Build a map of lineId -> lineName for display
  const lineNameMap = React.useMemo(() => {
    const map = new Map<string, string>();
    if (allLines) {
      for (const l of allLines) map.set(l.id, l.name);
    }
    if (fromLineId && fromLineName) map.set(fromLineId, fromLineName);
    return map;
  }, [allLines, fromLineId, fromLineName]);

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
            <Link to={backTo} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> {backLabel}
            </Link>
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
              <Link to="/stops" className="inline-block px-6 py-3 bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors">
                Browse All Stops
              </Link>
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
          <Link to={backTo} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
            <span>←</span> {backLabel}
          </Link>
        </nav>

        <ActiveDisruptionsBanner />

        <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
          <div className="p-6">
            <StopHeader stop={stop} />
            <StopLines lineIds={lineIds} isLoading={isLineIdsLoading} lineNameMap={lineNameMap} fromLineId={fromLineId} />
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
      <div className="flex items-center gap-3 mb-2">
        <h1 className="text-3xl font-bold text-gray-900">{stop.name}</h1>
        {stop.operationalState && stop.operationalState !== 'NORMAL' && (
          <OperationalStateBadge state={stop.operationalState} />
        )}
      </div>
      {stop.description && (
        <p className="text-gray-600 text-lg">{stop.description}</p>
      )}
    </div>
  );
}

function StopLines({ lineIds, isLoading, lineNameMap, fromLineId }: { lineIds: string[] | undefined; isLoading: boolean; lineNameMap: Map<string, string>; fromLineId?: string }) {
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

  // Sort so the from-line appears first
  const sortedLineIds = [...lineIds].sort((a, b) => {
    if (a === fromLineId) return -1;
    if (b === fromLineId) return 1;
    return 0;
  });

  return (
    <div className="mb-8">
      <h2 className="text-xl font-bold text-gray-900 mb-4">Serving Lines</h2>
      <div className="flex flex-wrap gap-2">
        {sortedLineIds.map((lineId) => {
          const name = lineNameMap.get(lineId) || 'View Line';
          const isFromLine = lineId === fromLineId;
          return (
            <Link
              key={lineId}
              to={`/lines/${lineId}`}
              className={`px-4 py-2 rounded-lg transition-colors ${
                isFromLine
                  ? 'bg-blue-600 text-white hover:bg-blue-700'
                  : 'bg-blue-100 text-blue-800 hover:bg-blue-200'
              }`}
            >
              {name}
            </Link>
          );
        })}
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
