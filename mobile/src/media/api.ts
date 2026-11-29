import { useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { ApiError, unwrap } from '@/api/errors';
import type { components } from '@/api/schema';

/**
 * What the app asks the backend about videos. The file itself never goes through the API: the
 * backend hands out addresses in the object store, to send the parts of a video to and to play
 * it from. `upload.ts` does the sending.
 */

export type Video = components['schemas']['Video'];
export type VideoUpload = components['schemas']['VideoUpload'];
export type VideoSource = Video['source'];

const VIDEOS = ['videos'] as const;

export const videoKey = (videoId: string) => [...VIDEOS, videoId] as const;

/** Starts the upload of a video, or asks where to go on: the answer lists the parts still missing. */
export async function startVideoUpload(
  videoId: string,
  file: { source: VideoSource; contentType: string; sizeBytes: number }
): Promise<VideoUpload> {
  return unwrap(
    await api.PUT('/api/v1/media/videos/{videoId}', {
      params: { path: { videoId } },
      body: file,
    })
  );
}

/** Says that every part was sent. The backend checks the video after that. */
export async function finishVideoUpload(videoId: string): Promise<Video> {
  return unwrap(
    await api.POST('/api/v1/media/videos/{videoId}/completion', { params: { path: { videoId } } })
  );
}

/** Removes a video, or gives up its upload. */
export async function deleteVideo(videoId: string): Promise<void> {
  unwrap(await api.DELETE('/api/v1/media/videos/{videoId}', { params: { path: { videoId } } }));
}

/** The check is still to come or under way: asking again soon will say more. */
export function isBeingChecked(video: Video): boolean {
  return video.status === 'UPLOADED' || video.status === 'CHECKING';
}

/**
 * A video with where to play it from. `null` when the backend no longer has it: a video nothing
 * was made of, or a rejected one whose time ran out. While the video is being checked this asks
 * again every couple of seconds. The addresses in the answer work for a quarter of an hour, so an
 * answer older than ten minutes is asked for anew.
 */
export function useVideo(videoId: string | undefined) {
  return useQuery({
    queryKey: videoKey(videoId ?? ''),
    queryFn: async (): Promise<Video | null> => {
      try {
        return unwrap(
          await api.GET('/api/v1/media/videos/{videoId}', {
            params: { path: { videoId: videoId ?? '' } },
          })
        );
      } catch (error) {
        if (error instanceof ApiError && error.code === 'video_not_found') {
          return null;
        }
        throw error;
      }
    },
    enabled: videoId !== undefined,
    staleTime: 10 * 60_000,
    refetchInterval: (query) => (query.state.data && isBeingChecked(query.state.data) ? 2000 : false),
  });
}
