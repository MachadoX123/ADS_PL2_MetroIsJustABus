import { expect, it } from 'vitest';
import { defaultReportDates, reportPeriod } from '../reportDates';

it('defaultReportDates_lisbonDayDiffersFromUtc_returnsSevenCalendarDays', () => {
  expect(defaultReportDates(new Date('2026-07-12T23:30:00Z'))).toEqual({
    fromDate: '2026-07-07',
    toDate: '2026-07-13',
  });
});

it.each([
  ['2026-03-29', '2026-03-29T00:00:00.000Z', '2026-03-29T23:00:00.000Z'],
  ['2026-10-25', '2026-10-24T23:00:00.000Z', '2026-10-26T00:00:00.000Z'],
])('reportPeriod_lisbonClockChange_convertsBothMidnightsFor%s', (day, from, to) => {
  expect(reportPeriod(day, day)).toEqual({ from, to });
});

it('reportPeriod_invalidOrReversedDates_returnsNoPeriod', () => {
  expect(reportPeriod('2026-02-30', '2026-03-03')).toBeNull();
  expect(reportPeriod('2026-03-03', '2026-03-02')).toBeNull();
  expect(reportPeriod('', '2026-03-02')).toBeNull();
});
