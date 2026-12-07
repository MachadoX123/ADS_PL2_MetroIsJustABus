export const LISBON_TIME_ZONE = 'Europe/Lisbon';

const dateFormatter = new Intl.DateTimeFormat('sv-SE', {
  timeZone: LISBON_TIME_ZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
});

const offsetFormatter = new Intl.DateTimeFormat('en-GB', {
  timeZone: LISBON_TIME_ZONE,
  timeZoneName: 'shortOffset',
});

function isCalendarDate(value: string) {
  const date = new Date(`${value}T00:00:00Z`);
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

function shiftCalendarDate(value: string, days: number) {
  const date = new Date(`${value}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().split('T')[0];
}

function lisbonOffsetMilliseconds(instant: number) {
  const parts = offsetFormatter.formatToParts(instant);
  const offset = parts.find((part) => part.type === 'timeZoneName')?.value ?? '';
  const match = /^GMT([+-])(\d+)(?::(\d+))?$/.exec(offset);
  if (!match) return 0;
  const sign = match[1] === '-' ? -1 : 1;
  return sign * (Number(match[2]) * 60 + Number(match[3] ?? 0)) * 60_000;
}

function lisbonMidnight(value: string) {
  const midnightAsUtc = Date.parse(`${value}T00:00:00Z`);
  const candidate = midnightAsUtc - lisbonOffsetMilliseconds(midnightAsUtc);
  return new Date(midnightAsUtc - lisbonOffsetMilliseconds(candidate)).toISOString();
}

export function defaultReportDates(now = new Date()) {
  const toDate = dateFormatter.format(now);
  return { fromDate: shiftCalendarDate(toDate, -6), toDate };
}

export function reportPeriod(fromDate: string, toDate: string) {
  if (!isCalendarDate(fromDate) || !isCalendarDate(toDate) || fromDate > toDate) return null;
  return {
    from: lisbonMidnight(fromDate),
    to: lisbonMidnight(shiftCalendarDate(toDate, 1)),
  };
}
