import { useInfiniteQuery, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import type { components } from '@/api/schema';

/**
 * What the app asks the backend about weekly reports. The backend writes a report on the Monday
 * after a week with a session in it, and writes it again when a session of the week changes. Every
 * number is the backend's; `words.ts` gives them names and units.
 */

export type WeeklyReportPage = components['schemas']['WeeklyReportPage'];
export type WeeklyReportSummary = components['schemas']['WeeklyReportSummary'];
export type WeeklyReport = components['schemas']['WeeklyReport'];
export type ReportCount = components['schemas']['WeeklyReportCount'];
export type ReportComparison = components['schemas']['WeeklyReportComparison'];
export type ReportImprovement = components['schemas']['WeeklyReportImprovement'];
export type ReportPlateau = components['schemas']['WeeklyReportPlateau'];
export type ReportMuscle = components['schemas']['WeeklyReportMuscle'];
export type ReportInsights = components['schemas']['WeeklyReportInsights'];
export type ReportMilestones = components['schemas']['WeeklyReportMilestones'];
export type Count = ReportCount['count'];

const REPORTS = ['weekly-reports'] as const;

/** The player's reports, the latest first, a stretch at a time, with the week that comes next. */
export function useWeeklyReports() {
  return useInfiniteQuery({
    queryKey: [...REPORTS, 'list'],
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET('/api/v1/weekly-reports', {
          params: { query: pageParam ? { before: pageParam } : {} },
        })
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.next,
  });
}

/** One report. What it is compared with comes only to members: the backend leaves it out for others. */
export function useWeeklyReport(reportId: string) {
  return useQuery({
    queryKey: [...REPORTS, 'report', reportId],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/weekly-reports/{reportId}', {
          params: { path: { reportId } },
        })
      ),
  });
}
