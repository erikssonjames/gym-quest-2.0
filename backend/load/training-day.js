// The load check: made-up players who each open the app, log a workout set by set the way the
// app sends it, and look at what it earned. Run with k6 against a backend that is NOT production
// and that sends its email to Mailpit, where this script reads the sign-up codes.
// docs/operations.md says how to run it and what the last run showed.
//
//   BASE_URL     the backend                      default http://host.docker.internal:8080
//   MAILPIT_URL  the mailbox its email ends up in default http://host.docker.internal:8025
//   PLAYERS      how many players at the peak     default 50
//   HOLD         how long the peak lasts          default 3m
import { check, fail, group, sleep } from 'k6';
import http from 'k6/http';
import { Trend } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://host.docker.internal:8080';
const MAILPIT_URL = __ENV.MAILPIT_URL || 'http://host.docker.internal:8025';
const PLAYERS = parseInt(__ENV.PLAYERS || '50', 10);
const HOLD = __ENV.HOLD || '3m';

// How long a finished workout takes to show up in the player's XP: the event chain behind it.
const paidAfter = new Trend('workout_paid_after', true);

export const options = {
  scenarios: {
    players: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '1m', target: PLAYERS },
        { duration: HOLD, target: PLAYERS },
        { duration: '20s', target: 0 },
      ],
      gracefulRampDown: '30s',
    },
  },
  thresholds: {
    // Signing up hashes a password, which is slow on purpose, and is left out of the limits.
    http_req_failed: ['rate<0.01'],
    'http_req_duration{kind:read}': ['p(95)<400', 'p(99)<1000'],
    'http_req_duration{kind:write}': ['p(95)<600', 'p(99)<1500'],
    workout_paid_after: ['p(95)<5000'],
    checks: ['rate>0.99'],
  },
};

const PASSWORD = 'load-check-only-password';

// One account per virtual user, made on its first turn.
let player = null;

function uuidv7() {
  const hex = (n, width) => n.toString(16).padStart(width, '0');
  const random = (bits) => Math.floor(Math.random() * 2 ** bits);
  const now = Date.now();
  return [
    hex(Math.floor(now / 0x10000), 8),
    hex(now % 0x10000, 4),
    '7' + hex(random(12), 3),
    hex(0x8000 + random(14), 4),
    hex(random(24), 6) + hex(random(24), 6),
  ].join('-');
}

function headers(kind, token) {
  const all = {
    'Content-Type': 'application/json',
    'X-Client-Session-Id': `load-check-${__VU}`,
    'X-App-Version': '0.1.0',
    'X-Platform': 'load',
  };
  if (token) {
    all.Authorization = `Bearer ${token}`;
  }
  return { headers: all, tags: { kind } };
}

// Every made-up player is old enough, and agrees to the terms the backend has in force.
const BIRTH_DATE = '1990-05-17';
let terms = null;

function termsInForce() {
  if (!terms) {
    terms = http.get(`${BASE_URL}/api/v1/meta`, headers('read')).json('termsVersion');
  }
  return terms;
}

function signUp() {
  const email = `load-${__VU}-${Date.now()}@example.com`;
  const asked = http.post(
    `${BASE_URL}/api/v1/auth/sign-up`,
    JSON.stringify({ email, birthDate: BIRTH_DATE }),
    headers('account')
  );
  if (asked.status !== 202) {
    fail(`sign-up refused: ${asked.status} ${asked.body}`);
  }
  let code = null;
  for (let attempt = 0; attempt < 40 && !code; attempt++) {
    sleep(0.25);
    const found = http.get(`${MAILPIT_URL}/api/v1/search?query=to:${email}`, { tags: { kind: 'mailbox' } });
    const messages = found.json('messages') || [];
    if (messages.length > 0) {
      const text = http
        .get(`${MAILPIT_URL}/api/v1/message/${messages[0].ID}`, { tags: { kind: 'mailbox' } })
        .json('Text');
      code = (text.match(/\b\d{6}\b/) || [null])[0];
    }
  }
  if (!code) {
    fail(`no sign-up code arrived for ${email}`);
  }
  const confirmed = http.post(
    `${BASE_URL}/api/v1/auth/sign-up/confirm`,
    JSON.stringify({ email, code, password: PASSWORD, birthDate: BIRTH_DATE, termsVersion: termsInForce() }),
    headers('account')
  );
  if (confirmed.status !== 200) {
    fail(`sign-up not confirmed: ${confirmed.status} ${confirmed.body}`);
  }
  const token = confirmed.json('accessToken');
  const named = http.patch(
    `${BASE_URL}/api/v1/me`,
    JSON.stringify({ username: `load_${__VU}_${Date.now() % 100000}` }),
    headers('account', token)
  );
  check(named, { 'username chosen': (r) => r.status === 200 });
  const catalog = http.get(`${BASE_URL}/api/v1/exercises`, headers('read', token)).json();
  return {
    email,
    token,
    refreshToken: confirmed.json('refreshToken'),
    tokenFrom: Date.now(),
    lifts: catalog.filter((exercise) => exercise.kind === 'WEIGHTS').slice(0, 3),
  };
}

/** The app renews its access token before the fifteen minutes are over. So does a player here. */
function renewIfOld() {
  if (Date.now() - player.tokenFrom < 10 * 60 * 1000) {
    return;
  }
  const renewed = http.post(
    `${BASE_URL}/api/v1/auth/refresh`,
    JSON.stringify({ refreshToken: player.refreshToken }),
    headers('account')
  );
  if (renewed.status === 200) {
    player.token = renewed.json('accessToken');
    player.refreshToken = renewed.json('refreshToken');
    player.tokenFrom = Date.now();
  }
}

function read(path) {
  const reply = http.get(`${BASE_URL}${path}`, headers('read', player.token));
  check(reply, { [`GET ${path.split('?')[0].replace(/[0-9a-f-]{36}/, ':id')}`]: (r) => r.status === 200 });
  return reply;
}

export default function () {
  if (!player) {
    player = signUp();
  }
  renewIfOld();

  group('open the app', () => {
    read('/api/v1/meta');
    read('/api/v1/me');
    read('/api/v1/progression');
    read('/api/v1/quests');
    read('/api/v1/workouts');
    read('/api/v1/notifications/unread');
  });
  sleep(1);

  const workoutId = uuidv7();
  const startedAt = new Date().toISOString();
  const sets = [];
  let xpBefore = 0;

  group('log a workout', () => {
    xpBefore = read('/api/v1/progression').json('totalXp');
    // Three lifts of three sets. The phone sends the whole workout after every change.
    for (const lift of player.lifts) {
      for (let set = 0; set < 3; set++) {
        sets.push({
          id: uuidv7(),
          exerciseId: lift.id,
          reps: 8,
          weightKg: 40,
          performedAt: new Date().toISOString(),
        });
        const saved = http.put(
          `${BASE_URL}/api/v1/workouts/${workoutId}`,
          JSON.stringify({ startedAt, sets }),
          headers('write', player.token)
        );
        check(saved, { 'workout saved': (r) => r.status === 200 });
        sleep(1);
      }
    }
    const finished = http.put(
      `${BASE_URL}/api/v1/workouts/${workoutId}`,
      JSON.stringify({ startedAt, finishedAt: new Date().toISOString(), sets }),
      headers('write', player.token)
    );
    check(finished, { 'workout finished': (r) => r.status === 200 });
  });

  group('see what it earned', () => {
    // The payout follows through the outbox. The app asks again shortly after; so does this.
    const finishedAt = Date.now();
    let settled = false;
    for (let attempt = 0; attempt < 20 && !settled; attempt++) {
      sleep(0.5);
      const paid = read(`/api/v1/progression/workouts?workoutId=${workoutId}`).json();
      settled = Array.isArray(paid) && paid.length > 0;
    }
    check(null, { 'workout settled within ten seconds': () => settled });
    if (settled) {
      paidAfter.add(Date.now() - finishedAt);
    }
    read('/api/v1/progression');
    read(`/api/v1/integrity/workouts/${workoutId}`);
    read(`/api/v1/records/workouts/${workoutId}`);
    read('/api/v1/quests');
    read('/api/v1/badges');
  });
  sleep(1);

  group('look around', () => {
    read('/api/v1/feed');
    read('/api/v1/records');
    const boards = read('/api/v1/leaderboards').json();
    const list = Array.isArray(boards) ? boards : boards.boards || [];
    if (list.length > 0) {
      read(`/api/v1/leaderboards/${list[__ITER % list.length].id}`);
    }
    read('/api/v1/notifications');
  });
  sleep(2);
}
