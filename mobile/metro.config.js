const { getSentryExpoConfig } = require('@sentry/react-native/metro');
const { withUniwindConfig } = require('uniwind/metro');

// Expo's own Metro configuration, with one addition by the crash reporter: every bundle gets an
// id, which is how a report from a release build finds the source map that was uploaded for it.
const config = getSentryExpoConfig(__dirname);

// Uniwind turns className into styles. It must be the outermost wrapper of the Metro config.
module.exports = withUniwindConfig(config, {
  cssEntryFile: './src/global.css',
  dtsFile: './src/uniwind-types.d.ts',
});
