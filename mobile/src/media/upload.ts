import { ApiError } from '@/api/errors';

import { finishVideoUpload, startVideoUpload, type Video, type VideoSource } from './api';
import { openParts } from './part-reader';

/**
 * Sends a video to the object store in parts. The backend says which parts are missing and where
 * each goes; this reads them from the file one at a time and PUTs them. A part that fails is tried
 * again, and when the addresses have run out, or a part went missing, the backend is asked anew
 * where to go on. So a lost connection costs one part, not the whole video.
 */

/** A video the player picked or recorded, as far as the upload needs to know it. */
export type PickedVideo = {
  /** Where the file is on the phone. In a browser, a `blob:` address. */
  uri: string;
  /** The file itself, in a browser, where it cannot be read by address. */
  file?: Blob;
  sizeBytes: number;
  contentType: string;
  source: VideoSource;
};

export type UploadProgress = { sentBytes: number; totalBytes: number };

/** How often one part is tried before the upload stops. */
const PART_ATTEMPTS = 3;

/** How often the backend is asked where to go on before the upload stops. */
const ROUNDS = 3;

/** The bytes part `number` (counted from 1) covers, as `[from, to)`. */
export function partRange(number: number, partSize: number, sizeBytes: number): [number, number] {
  const from = (number - 1) * partSize;
  return [from, Math.min(from + partSize, sizeBytes)];
}

/** How much of the file the store has, given the parts that are still missing. */
export function bytesSent(missing: number[], partSize: number, sizeBytes: number): number {
  const outstanding = missing.reduce((sum, number) => {
    const [from, to] = partRange(number, partSize, sizeBytes);
    return sum + (to - from);
  }, 0);
  return sizeBytes - outstanding;
}

/** The store refused a part in a way that asking for new addresses can fix. */
class PartRefused extends Error {}

async function putPart(url: string, body: Uint8Array | Blob): Promise<void> {
  let failure: unknown;
  for (let attempt = 1; attempt <= PART_ATTEMPTS; attempt++) {
    try {
      const response = await fetch(url, {
        method: 'PUT',
        // Said out loud, because a phone would otherwise make up a type of its own.
        headers: { 'Content-Type': 'application/octet-stream' },
        body: body as BodyInit,
      });
      if (response.ok) {
        return;
      }
      if (response.status < 500) {
        // The address ran out, or the upload was given up on the backend.
        throw new PartRefused(`The store refused a part (${response.status}).`);
      }
      failure = new Error(`The store could not take a part (${response.status}).`);
    } catch (error) {
      if (error instanceof PartRefused) {
        throw error;
      }
      // No answer at all: the connection.
      failure = error;
    }
    if (attempt < PART_ATTEMPTS) {
      await new Promise((resolve) => setTimeout(resolve, attempt * 1000));
    }
  }
  throw failure;
}

/**
 * Uploads a video under an id the phone chose (UUIDv7) and returns it as the backend has it once
 * every part is there. The backend checks it after that; `useVideo` follows the check. Calling
 * this again with the same id and file goes on where the last call stopped.
 */
export async function uploadVideo(
  videoId: string,
  video: PickedVideo,
  onProgress: (progress: UploadProgress) => void = () => undefined
): Promise<Video> {
  const file = { source: video.source, contentType: video.contentType, sizeBytes: video.sizeBytes };
  for (let round = 1; round <= ROUNDS; round++) {
    const plan = await startVideoUpload(videoId, file);
    let sent = bytesSent(
      plan.parts.map((part) => part.number),
      plan.partSize,
      video.sizeBytes
    );
    onProgress({ sentBytes: sent, totalBytes: video.sizeBytes });

    const parts = openParts(video);
    try {
      for (const part of plan.parts) {
        const [from, to] = partRange(part.number, plan.partSize, video.sizeBytes);
        await putPart(part.url, await parts.read(from, to));
        sent += to - from;
        onProgress({ sentBytes: sent, totalBytes: video.sizeBytes });
      }
    } catch (error) {
      if (error instanceof PartRefused && round < ROUNDS) {
        continue;
      }
      throw error;
    } finally {
      parts.close();
    }

    try {
      return await finishVideoUpload(videoId);
    } catch (error) {
      // A part did not arrive as it was sent. The next round learns which.
      if (!(error instanceof ApiError && error.code === 'upload_incomplete') || round === ROUNDS) {
        throw error;
      }
    }
  }
  throw new Error('The video could not be uploaded.');
}
