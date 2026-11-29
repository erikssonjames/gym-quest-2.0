import { Fragment, useEffect } from 'react';

import { formatDay } from '@/lib/format';
import { markNotificationsRead, useNotifications } from '@/notifications/api';
import { notificationHref, notificationIcon } from '@/notifications/labels';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';

/**
 * What the player was told, the newest first: who followed, reacted or commented, a badge tier
 * that was reached, what a reviewer decided. Each is the backend's own sentence and opens the
 * thing it is about. Opening this screen counts everything on it as read; what was unread until
 * then keeps its colour while the screen is open.
 */
export default function NotificationsScreen() {
  const notifications = useNotifications();
  const newest = notifications.data?.pages[0]?.notifications[0]?.id;

  useEffect(() => {
    if (newest) {
      markNotificationsRead(newest).catch(() => undefined);
    }
  }, [newest]);

  if (!notifications.data) {
    return notifications.isError ? (
      <ErrorState error={notifications.error} onRetry={() => notifications.refetch()} />
    ) : (
      <Loading label="Loading your notifications" />
    );
  }
  const told = notifications.data.pages.flatMap((page) => page.notifications);

  return (
    <Screen>
      <ScreenHeader title="Notifications" backTo="/feed" />

      <Card size="flush">
        {told.length === 0 && (
          <EmptyState
            icon="notifications"
            title="Nothing yet"
            line="Followers, reactions, comments and what a reviewer decides show up here."
          />
        )}
        {told.map((notification, index) => (
          <Fragment key={notification.id}>
            {index > 0 && <Divider />}
            <ListRow
              href={notificationHref(notification.target, notification.targetId)}
              leading={
                <IconTile
                  name={notificationIcon(notification.kind)}
                  tone={notification.read ? 'neutral' : 'primary'}
                />
              }
              title={notification.text}
              titleLines={3}
              subtitle={formatDay(notification.createdAt)}
            />
          </Fragment>
        ))}
      </Card>

      {notifications.hasNextPage && (
        <SubmitButton
          variant="secondary"
          submitting={notifications.isFetchingNextPage}
          onPress={() => notifications.fetchNextPage()}>
          Show older ones
        </SubmitButton>
      )}

      <Section label="Settings">
        <Card size="flush">
          <ListRow
            href="/social-settings"
            leading={<IconTile name="privacy" />}
            title="Privacy and notifications"
            subtitle="Who sees you, and what is sent to your phone"
          />
        </Card>
      </Section>
    </Screen>
  );
}
