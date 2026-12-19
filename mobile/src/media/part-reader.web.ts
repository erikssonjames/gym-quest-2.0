import type { PartReader } from './part-reader';
import type { PickedVideo } from './upload';

/** In a browser the picker hands over the file itself, and a slice of it is read as it is sent. */
export function openParts(video: Pick<PickedVideo, 'uri' | 'file'>): PartReader {
  const file = video.file;
  if (!file) {
    throw new Error('The browser did not hand over the file.');
  }
  return {
    read: async (from, to) => file.slice(from, to),
    close: () => undefined,
  };
}

/** A browser cannot look a file up by its address; the picker has to say how big it is. */
export function sizeOf(): number {
  return 0;
}
