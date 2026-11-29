import { formatDayInSentence, formatDuration, joinMeta } from '@/lib/format';

import type { Video } from './api';

/**
 * What there is to know about a video besides the picture, on one line: how long it is, where the
 * phone says it came from, and when the file says it was recorded. A reviewer weighs the last two;
 * neither is proof.
 */
export function describeVideo(video: Video, now: Date = new Date()): string {
  return joinMeta(
    video.durationMs !== undefined && formatDuration(Math.max(1, Math.round(video.durationMs / 1000))),
    video.source === 'CAMERA' ? 'Recorded for this upload' : 'Picked from the phone',
    video.recordedAt && `File dated ${formatDayInSentence(video.recordedAt, now)}`
  );
}

/**
 * Where a video stands, in a sentence, for when there is nothing to play. Undefined when it can be
 * played.
 */
export function videoStanding(video: Video | null): string | undefined {
  if (video === null) {
    return 'This video is no longer kept.';
  }
  switch (video.status) {
    case 'UPLOADING':
      return 'This video is still being uploaded.';
    case 'UPLOADED':
    case 'CHECKING':
      return 'This video is being checked. That takes a moment.';
    case 'FAILED':
      return video.problem ?? 'This video could not be used.';
    default:
      return undefined;
  }
}

/** How far an upload is, as a share from 0 to 1 and in megabytes: `12 of 48 MB`. */
export function describeUpload(sentBytes: number, totalBytes: number): { share: number; label: string } {
  const megabytes = (bytes: number) => Math.max(1, Math.round(bytes / (1024 * 1024)));
  return {
    share: totalBytes > 0 ? sentBytes / totalBytes : 0,
    label: `${sentBytes === 0 ? 0 : megabytes(sentBytes)} of ${megabytes(totalBytes)} MB`,
  };
}
