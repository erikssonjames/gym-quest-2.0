// Sends the app's JavaScript and pictures to phones that already have the app, without the store.
//
//   pnpm ota "What it fixes"                      to everybody with the app from the store
//   pnpm ota "What it fixes" --channel preview    to the preview builds only
//   pnpm ota "What it fixes" --dry-run            makes the bundle and checks it, sends nothing
//
// Only installed builds with the same version as app.json get it. docs/beta.md says what may go out this way.
//
// The bundle is made here and not by `eas update`, which takes its variables from EAS's website and would
// leave out the ones in eas.json. The app would then look for its backend on the phone itself.
import { execFileSync, spawnSync } from 'node:child_process';
import { readFileSync, readdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const { values, positionals } = parseArgs({
  allowPositionals: true,
  options: {
    channel: { type: 'string', default: 'production' },
    'dry-run': { type: 'boolean', default: false },
  },
});
const message = positionals.join(' ');

function stop(reason) {
  console.error(reason);
  process.exit(1);
}

// The message passes through a shell, because npx is a script on Windows.
if (!/^[\p{L}\p{N} .,:;()/+-]+$/u.test(message)) {
  stop('Say what the update fixes, in letters, digits and plain punctuation: pnpm ota "What it fixes"');
}

const readJson = (file) => JSON.parse(readFileSync(join(root, file), 'utf8'));
const { version } = readJson('app.json').expo;
const profile = Object.values(readJson('eas.json').build).find((it) => it.channel === values.channel);
if (!profile?.env?.EXPO_PUBLIC_API_URL) {
  stop(`No profile in eas.json has the channel "${values.channel}" and an EXPO_PUBLIC_API_URL.`);
}

const git = (...args) => execFileSync('git', args, { cwd: root, encoding: 'utf8' }).trim();
if (!values['dry-run'] && git('status', '--porcelain', '--', '.')) {
  stop('There are changes in mobile/ that are not committed. Commit them, so it is known what was sent.');
}

// The developer's own .env and shell must not end up on anybody's phone.
const env = { ...process.env, EXPO_NO_DOTENV: '1' };
for (const name of Object.keys(env)) {
  if (name.startsWith('EXPO_PUBLIC_')) {
    delete env[name];
  }
}
Object.assign(env, profile.env);

function run(command, args, options = {}) {
  const { status } = spawnSync(command, args, { cwd: root, env, stdio: 'inherit', ...options });
  if (status !== 0) {
    stop('Stopped: nothing was sent.');
  }
}

run(process.execPath, [
  join(root, 'node_modules/expo/bin/cli'),
  'export',
  '--platform',
  'ios',
  '--output-dir',
  'dist',
  '--clear',
]);

const bundles = readdirSync(join(root, 'dist'), { recursive: true }).filter((file) => file.endsWith('.hbc'));
if (bundles.length === 0) {
  stop('There is no bundle in dist/. Nothing was sent.');
}
for (const [name, value] of Object.entries(profile.env)) {
  if (!bundles.every((file) => readFileSync(join(root, 'dist', file)).includes(value))) {
    stop(`The bundle does not contain ${name} (${value}). Nothing was sent.`);
  }
}

console.log(`\nVersion ${version}, channel ${values.channel}, commit ${git('rev-parse', '--short', 'HEAD')}.`);
if (values['dry-run']) {
  console.log('The bundle is in dist/. Nothing was sent.');
} else {
  run(
    'npx',
    [
      '--yes',
      'eas-cli@latest',
      'update',
      '--channel',
      values.channel,
      '--environment',
      values.channel,
      '--platform',
      'ios',
      '--input-dir',
      'dist',
      '--skip-bundler',
      '--message',
      `"${message}"`,
    ],
    { shell: true },
  );
}
