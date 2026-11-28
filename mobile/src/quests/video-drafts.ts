import AsyncStorage from '@react-native-async-storage/async-storage';
import { useSyncExternalStore } from 'react';
import { Platform } from 'react-native';

import { newId } from '@/lib/ids';
import type { PickedVideo } from '@/media/upload';

/**
 * The videos a player has picked for a skill quest and not handed in yet. An upload goes on from
 * where it stopped only if it is started again with the same id and the same file, so both are
 * remembered here, on the phone, until the video is handed in or given up. Kept per user, and
 * outside React like the workouts in `training/store.ts`.
 *
 * In a browser the file itself cannot be kept across a reload, only for as long as the page lives.
 */
export type VideoDraft = {
  questId: string;
  /** The id the video will be handed in under. Chosen once, so handing in twice hands in once. */
  submissionId: string;
  videoId: string;
  video: Omit<PickedVideo, 'file'>;
  /** Every part of the video is in the store, and the backend is checking it or has. */
  uploaded: boolean;
};

type State = {
  /** False until the stored drafts of the signed-in user have been read. */
  loaded: boolean;
  byQuest: Record<string, VideoDraft>;
};

const EMPTY: State = { loaded: false, byQuest: {} };

let userId: string | null = null;
let state: State = EMPTY;
let writing: Promise<void> = Promise.resolve();
const listeners = new Set<() => void>();

/** The files of this run's drafts, by video id. A browser has no other way back to them. */
const files = new Map<string, Blob>();

const storageKey = (user: string) => `gymquest.quest-videos.${user}`;

function set(next: State) {
  state = next;
  if (userId && next.loaded) {
    const key = storageKey(userId);
    // One write after the other, so an older state can never land on top of a newer one.
    writing = writing
      .then(() => AsyncStorage.setItem(key, JSON.stringify(next.byQuest)))
      .catch(() => undefined);
  }
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

const getState = () => state;

/** The video the player picked for this quest and has not handed in, if there is one. */
export function useVideoDraft(questId: string): VideoDraft | undefined {
  return useSyncExternalStore(subscribe, getState, getState).byQuest[questId];
}

/**
 * Reads the drafts this user left on the phone, and forgets them again when the returned function
 * is called. For an effect that runs while somebody is signed in.
 */
export function startVideoDrafts(user: string): () => void {
  userId = user;
  AsyncStorage.getItem(storageKey(user))
    .then((text) => (text ? (JSON.parse(text) as Record<string, VideoDraft>) : {}))
    // Unreadable storage means nothing is pending, not a crash on launch.
    .catch(() => ({}))
    .then((byQuest) => {
      if (userId === user) {
        set({ loaded: true, byQuest });
      }
    });
  return () => {
    userId = null;
    state = EMPTY;
    files.clear();
    listeners.forEach((listener) => listener());
  };
}

/** Remembers a video the player just picked for a quest, under new ids. Replaces an earlier pick. */
export function beginVideoDraft(questId: string, picked: PickedVideo): VideoDraft {
  const { file, ...video } = picked;
  const draft: VideoDraft = {
    questId,
    submissionId: newId(),
    videoId: newId(),
    video,
    uploaded: false,
  };
  if (file) {
    files.set(draft.videoId, file);
  }
  set({ ...state, byQuest: { ...state.byQuest, [questId]: draft } });
  return draft;
}

/** Notes that the whole video has arrived in the store. */
export function markVideoUploaded(questId: string): void {
  const draft = state.byQuest[questId];
  if (draft) {
    set({ ...state, byQuest: { ...state.byQuest, [questId]: { ...draft, uploaded: true } } });
  }
}

/** Forgets the draft of a quest: its video was handed in, or the player wants another. */
export function dropVideoDraft(questId: string): void {
  const draft = state.byQuest[questId];
  if (!draft) {
    return;
  }
  files.delete(draft.videoId);
  const { [questId]: dropped, ...rest } = state.byQuest;
  set({ ...state, byQuest: rest });
}

/** The draft's video as the upload takes it, with the file where this run still has it. */
export function pickedOf(draft: VideoDraft): PickedVideo {
  return { ...draft.video, file: files.get(draft.videoId) };
}

/**
 * Whether an upload that stopped can go on. A phone reads the file from where it is; a browser
 * needs the file it was handed, which a reload loses.
 */
export function canContinueUpload(draft: VideoDraft): boolean {
  return Platform.OS !== 'web' || files.has(draft.videoId);
}
