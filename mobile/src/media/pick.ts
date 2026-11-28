import * as ImagePicker from 'expo-image-picker';

import type { VideoSource } from './api';
import { sizeOf } from './part-reader';
import type { PickedVideo } from './upload';

/**
 * Getting a video from the player: recorded now with the phone's camera, or picked from the videos
 * already on the phone. Both go through the system's own screens. The length and size of what
 * comes back are whatever the phone made; the backend is the one that says what is too much.
 */

/** The camera could not be used because the player said no to it. */
export class CameraRefused extends Error {
  constructor() {
    super('GymQuest is not allowed to use the camera. You can change that in the phone settings.');
    this.name = 'CameraRefused';
  }
}

/** What a file is, going by its name, for a picker that did not say. */
export function contentTypeOf(name: string | null | undefined): string {
  const extension = name?.split('.').pop()?.toLowerCase();
  if (extension === 'mov' || extension === 'qt') {
    return 'video/quicktime';
  }
  if (extension === 'webm') {
    return 'video/webm';
  }
  return 'video/mp4';
}

function picked(result: ImagePicker.ImagePickerResult, source: VideoSource): PickedVideo | null {
  const asset = result.canceled ? undefined : result.assets[0];
  if (!asset) {
    return null;
  }
  return {
    uri: asset.uri,
    file: asset.file,
    sizeBytes: asset.fileSize ?? asset.file?.size ?? sizeOf(asset.uri),
    contentType: asset.mimeType ?? contentTypeOf(asset.fileName ?? asset.uri),
    source,
  };
}

/** Lets the player pick a video that is already on the phone. `null` when they pick none. */
export async function pickVideo(): Promise<PickedVideo | null> {
  // The picker itself needs no permission. iOS asks for one right after a video is picked, so it
  // is asked for up front; a "no" still lets the player pick.
  await ImagePicker.requestMediaLibraryPermissionsAsync().catch(() => undefined);
  return picked(await ImagePicker.launchImageLibraryAsync({ mediaTypes: ['videos'] }), 'LIBRARY');
}

/**
 * Lets the player record a video with the phone's camera. `null` when they back out.
 *
 * @param maxSeconds where the camera stops by itself, on phones whose camera listens to that
 */
export async function recordVideo(maxSeconds: number): Promise<PickedVideo | null> {
  const permission = await ImagePicker.requestCameraPermissionsAsync();
  if (!permission.granted) {
    throw new CameraRefused();
  }
  return picked(
    await ImagePicker.launchCameraAsync({ mediaTypes: ['videos'], videoMaxDuration: maxSeconds }),
    'CAMERA'
  );
}
