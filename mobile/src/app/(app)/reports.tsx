import { Fragment } from 'react';

import { useWeeklyReports } from '@/reports/api';
import { comingLine, summaryLine, weekName } from '@/reports/words';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';

/**
 * Every weekly report of the player, the latest first, and the week whose report is still to come.
 * Everybody has them; what a report compares a week with is a part of HeroWeight Plus.
 */
export default function ReportsScreen() {
  const reports = useWeeklyReports();

  if (!reports.data) {
    return reports.isError ? (
      <ErrorState error={reports.error} onRetry={() => reports.refetch()} />
    ) : (
      <Loading label="Loading your weekly reports" />
    );
  }
  const written = reports.data.pages.flatMap((page) => page.reports);
  const coming = reports.data.pages[0]?.coming;

  return (
    <Screen>
      <ScreenHeader
        title="Weekly reports"
        subtitle="What each week you trained came to, written on the Monday after."
        backTo="/progress"
      />

      {coming && (
        <Section label="Next">
          <Card size="flush">
            <ListRow
              leading={<IconTile name="held" />}
              title={weekName(coming)}
              titleLines={2}
              subtitle={comingLine(coming.readyAt)}
            />
          </Card>
        </Section>
      )}

      <Section label="Reports">
        <Card size="flush">
          {written.length === 0 && (
            <EmptyState
              icon="weeklyReport"
              title="No report yet"
              line="A week with a session in it gets a report on the Monday after."
            />
          )}
          {written.map((report, index) => (
            <Fragment key={report.id}>
              {index > 0 && <Divider />}
              <ListRow
                href={{ pathname: '/reports/[id]', params: { id: report.id } }}
                leading={<IconTile name="weeklyReport" tone="primary" />}
                title={weekName(report)}
                subtitle={summaryLine(report)}
              />
            </Fragment>
          ))}
        </Card>
      </Section>

      {reports.hasNextPage && (
        <SubmitButton
          variant="secondary"
          submitting={reports.isFetchingNextPage}
          onPress={() => reports.fetchNextPage()}>
          Show older ones
        </SubmitButton>
      )}
    </Screen>
  );
}
