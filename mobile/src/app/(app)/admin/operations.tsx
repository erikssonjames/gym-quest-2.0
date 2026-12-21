import { Fragment } from 'react';
import { View } from 'react-native';

import { formatCount, formatNumber } from '@/lib/format';
import { useOperations, useRunChecks, type DataCheck, type JobRun } from '@/operations/api';
import {
  checkLine,
  eventsLine,
  formatBytes,
  formatMoment,
  jobLine,
  jobTitle,
  jobTrouble,
  troubles,
  verdict,
} from '@/operations/labels';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * For admins: how the service itself is doing. What the data health checks found, how each
 * scheduled job last fared, and what is still waiting between the modules, all as the backend
 * tells it. Nothing here repairs anything: a finding is for a person to look into, and
 * `docs/operations.md` says how. The backend refuses everyone who is not an admin.
 */
export default function OperationsScreen() {
  const operations = useOperations();
  const run = useRunChecks();

  if (!operations.data) {
    return operations.isError ? (
      <ErrorState error={operations.error} onRetry={() => operations.refetch()} />
    ) : (
      <Loading label="Loading how the service is doing" />
    );
  }

  const { checks, jobs, events, reviews, databaseBytes, accounts, at } = operations.data;
  const inOrder = troubles(operations.data) === 0;
  const eventsInOrder = events.late === 0 && events.abandoned === 0;

  return (
    <Screen>
      <ScreenHeader
        title="Operations"
        subtitle="How the service itself is doing. Nothing here is repaired by itself."
        backTo="/settings"
      />

      <Card>
        <View className="flex-row items-center gap-3">
          <IconTile
            name={inOrder ? 'done' : 'error'}
            tone={inOrder ? 'success' : 'danger'}
            size="lg"
            round
          />
          <View className="min-w-0 flex-1 gap-0.5">
            <Text variant="heading">{verdict(operations.data)}</Text>
            <Text variant="muted">As of {formatMoment(at)}</Text>
          </View>
        </View>
        <ErrorNotice error={run.error} />
        <SubmitButton variant="secondary" submitting={run.isPending} onPress={() => run.mutate()}>
          Run the checks now
        </SubmitButton>
      </Card>

      <Section label="Data health">
        <Card size="flush">
          {checks.map((check, index) => (
            <Fragment key={check.name}>
              {index > 0 && <Divider />}
              <CheckRow check={check} />
            </Fragment>
          ))}
        </Card>
      </Section>

      <Section label="Between the modules">
        <Card size="flush">
          <ListRow
            leading={
              <IconTile name="events" tone={eventsInOrder ? 'neutral' : 'danger'} />
            }
            title="Events"
            titleLines={2}
            subtitle={eventsLine(events)}
          />
          <Divider />
          <ListRow
            href="/admin/reviews"
            leading={<IconTile name="review" />}
            title="Review queue"
            subtitle={
              reviews.open === 0
                ? 'Nothing waits'
                : `${formatCount(reviews.open, 'thing')} waiting${
                    reviews.oldestOpenedAt ? `, the oldest since ${formatMoment(reviews.oldestOpenedAt)}` : ''
                  }`
            }
          />
          {/* A report is the one kind with a promise on it: an answer within a day. */}
          {reviews.reportsOpen > 0 && (
            <>
              <Divider />
              <ListRow
                href="/admin/reviews"
                leading={<IconTile name="report" tone="danger" />}
                title={`${formatCount(reviews.reportsOpen, 'report')} to answer within a day`}
                subtitle={
                  reviews.oldestReportOpenedAt
                    ? `The oldest came in ${formatMoment(reviews.oldestReportOpenedAt)}`
                    : undefined
                }
              />
            </>
          )}
        </Card>
      </Section>

      <Section label="Jobs">
        <Card size="flush">
          {jobs.length === 0 && (
            <ListRow leading={<IconTile name="job" />} title="No job has run yet" />
          )}
          {jobs.map((job, index) => (
            <Fragment key={job.name}>
              {index > 0 && <Divider />}
              <JobRow job={job} />
            </Fragment>
          ))}
        </Card>
      </Section>

      <Section label="Size">
        <Card size="flush">
          <ListRow
            leading={<IconTile name="database" />}
            title="Database"
            subtitle={formatBytes(databaseBytes)}
          />
          <Divider />
          <ListRow
            leading={<IconTile name="players" />}
            title="Accounts"
            subtitle={formatNumber(accounts)}
          />
        </Card>
      </Section>
    </Screen>
  );
}

/** One check: the sentence that should hold, what the last run found, and the first few findings. */
function CheckRow({ check }: { check: DataCheck }) {
  const well = check.status === 'OK';
  const waiting = check.status === 'NOT_RUN';
  return (
    <View>
      <ListRow
        leading={
          <IconTile
            name={well ? 'done' : waiting ? 'note' : 'error'}
            tone={well ? 'success' : waiting ? 'neutral' : 'danger'}
          />
        }
        title={check.holds}
        titleLines={3}
        subtitle={checkLine(check)}
      />
      {check.examples.length > 0 && (
        <View className="px-4 pb-4">
          <NoteList notes={check.examples} />
        </View>
      )}
    </View>
  );
}

/** One job: how often it runs and when it last worked, and what went wrong when something did. */
function JobRow({ job }: { job: JobRun }) {
  const trouble = jobTrouble(job);
  return (
    <View>
      <ListRow
        leading={<IconTile name="job" tone={trouble ? 'danger' : 'neutral'} />}
        title={jobTitle(job.name)}
        subtitle={jobLine(job)}
      />
      {trouble && (
        <View className="px-4 pb-4">
          <NoteList notes={[trouble]} />
        </View>
      )}
    </View>
  );
}
