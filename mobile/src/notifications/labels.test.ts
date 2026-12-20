import { notificationHref, notificationIcon, PUSH_GROUPS } from './labels';

describe('notificationHref', () => {
  it('opens the post, the player or the session a notification names', () => {
    expect(notificationHref('POST', 'post-1')).toEqual({
      pathname: '/posts/[id]',
      params: { id: 'post-1' },
    });
    expect(notificationHref('PLAYER', 'user-1')).toEqual({
      pathname: '/players/[id]',
      params: { id: 'user-1' },
    });
    expect(notificationHref('SESSION', 'workout-1')).toEqual({
      pathname: '/sessions/[id]',
      params: { id: 'workout-1' },
    });
    expect(notificationHref('WEEKLY_REPORT', 'report-1')).toEqual({
      pathname: '/reports/[id]',
      params: { id: 'report-1' },
    });
  });

  it('opens a screen of its own for the rest', () => {
    expect(notificationHref('FOLLOW_REQUESTS', undefined)).toBe('/follow-requests');
    expect(notificationHref('BADGES', undefined)).toBe('/progress');
    expect(notificationHref('QUESTS', undefined)).toBe('/quests');
    expect(notificationHref('LEADERBOARDS', undefined)).toBe('/leaderboards');
    expect(notificationHref('STANDING', undefined)).toBe('/standing');
  });

  it('leads nowhere without the thing it names, or for a target this build does not know', () => {
    expect(notificationHref('POST', undefined)).toBeUndefined();
    expect(notificationHref('SOMETHING_NEW', 'id')).toBeUndefined();
    expect(notificationHref('', undefined)).toBeUndefined();
  });
});

describe('notificationIcon', () => {
  it('has an icon for every kind', () => {
    expect(notificationIcon('NEW_FOLLOWER')).toBe('follow');
    expect(notificationIcon('COMMENT')).toBe('comment');
    expect(notificationIcon('BADGE')).toBe('xp');
    expect(notificationIcon('SANCTION')).toBe('standing');
    expect(notificationIcon('WEEKLY_REPORT')).toBe('weeklyReport');
  });
});

describe('PUSH_GROUPS', () => {
  it('lists every switch the backend keeps, once', () => {
    expect(PUSH_GROUPS.map((group) => group.key)).toEqual([
      'follows',
      'reactions',
      'comments',
      'rewards',
      'reviews',
      'reports',
    ]);
  });
});
