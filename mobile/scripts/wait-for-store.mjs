// Waits until a build is made and sent to App Store Connect, for the workflow "Release app":
//
//   node scripts/wait-for-store.mjs <build id>
//
// "eas build" can wait too, but it once kept waiting for hours after everything was done. This asks for the
// status again every time, and one question that fails or hangs does not end it.
import { execFileSync } from 'node:child_process';

const buildId = process.argv[2];
if (!/^[0-9a-f-]{36}$/.test(buildId ?? '')) {
  console.error('Say which build to wait for: node scripts/wait-for-store.mjs <build id>');
  process.exit(1);
}

const minutes = 60_000;
const giveUpAt = Date.now() + 120 * minutes;
const failed = ['ERRORED', 'CANCELED'];

function eas(command) {
  try {
    const answer = execFileSync(`npx --yes eas-cli@latest ${command}`, {
      shell: true,
      encoding: 'utf8',
      timeout: 2 * minutes,
      maxBuffer: 64 * 1024 * 1024,
      stdio: ['ignore', 'pipe', 'ignore'],
    });
    return JSON.parse(answer);
  } catch {
    console.log(`No answer to "eas ${command}", asking again.`);
    return undefined;
  }
}

let last;
while (Date.now() < giveUpAt) {
  const build = eas(`build:view ${buildId} --json`)?.status;
  const submissions = eas('submit:list --platform ios --limit 50 --json --non-interactive');
  const submission = submissions?.find((one) => one.submittedBuild?.id === buildId)?.status;

  const now = `Build: ${build ?? 'unknown'}, submission: ${submission ?? 'unknown'}`;
  if (now !== last) console.log(`${new Date().toISOString()} ${now}`);
  last = now;

  if (submission === 'FINISHED') process.exit(0);
  if (failed.includes(build) || failed.includes(submission)) {
    console.error('::error::The build did not reach App Store Connect. Its page on expo.dev says why.');
    process.exit(1);
  }
  await new Promise((resolve) => setTimeout(resolve, minutes));
}

console.error('::error::The build was not in App Store Connect after two hours. Look at its page on expo.dev.');
process.exit(1);
