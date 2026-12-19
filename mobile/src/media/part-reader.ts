import { File } from 'expo-file-system';

import type { PickedVideo } from './upload';

/** Reads a file a piece at a time, so that a video never has to fit into memory as a whole. */
export type PartReader = {
  /** The bytes from `from` up to, not including, `to`. One read at a time. */
  read: (from: number, to: number) => Promise<Uint8Array | Blob>;
  close: () => void;
};

/**
 * On a phone: a handle on the file, moved to where each part starts. `File.slice` would do the
 * same in one line, but it reads the whole file into memory for every slice.
 */
export function openParts(video: Pick<PickedVideo, 'uri' | 'file'>): PartReader {
  const handle = new File(video.uri).open();
  return {
    read: async (from, to) => {
      handle.offset = from;
      return handle.readBytes(to - from);
    },
    close: () => handle.close(),
  };
}

/** The size of a file on the phone, for a picker that did not say. */
export function sizeOf(uri: string): number {
  return new File(uri).size;
}
