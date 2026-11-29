import { ApiError } from '@/api/errors';

import type { Video, VideoUpload } from './api';
import { bytesSent, partRange, uploadVideo, type PickedVideo } from './upload';

const mockStartUpload = jest.fn();
const mockFinishUpload = jest.fn();

jest.mock('./api', () => ({
  startVideoUpload: (...args: unknown[]) => mockStartUpload(...args),
  finishVideoUpload: (...args: unknown[]) => mockFinishUpload(...args),
}));

// A file of ten bytes, "0123456789", read a slice at a time.
const mockClosed = jest.fn();
jest.mock('./part-reader', () => ({
  openParts: () => ({
    read: async (from: number, to: number) => new TextEncoder().encode('0123456789'.slice(from, to)),
    close: () => mockClosed(),
  }),
}));

const ID = '019ab000-0000-7000-8000-000000000001';
const FILE: PickedVideo = { uri: 'file:///lift.mp4', sizeBytes: 10, contentType: 'video/mp4', source: 'CAMERA' };

function video(status: Video['status']): Video {
  return { id: ID, status, source: 'CAMERA', sizeBytes: 10, underReview: false, createdAt: '2026-11-28T10:00:00Z' };
}

function plan(...missing: number[]): VideoUpload {
  return {
    video: video('UPLOADING'),
    partSize: 4,
    parts: missing.map((number) => ({ number, url: `https://store.example/part-${number}` })),
  };
}

/** Stands in for the object store: answers each PUT with the next status, and records what was sent. */
function store(...statuses: (number | 'offline')[]) {
  const puts: { url: string; body: string }[] = [];
  globalThis.fetch = jest.fn(async (url: RequestInfo | URL, init?: RequestInit) => {
    puts.push({ url: String(url), body: new TextDecoder().decode(init?.body as Uint8Array) });
    const status = statuses.shift() ?? 200;
    if (status === 'offline') {
      throw new TypeError('Network request failed');
    }
    return new Response(null, { status });
  }) as typeof fetch;
  return puts;
}

beforeEach(() => {
  jest.useFakeTimers({ doNotFake: ['nextTick', 'queueMicrotask'] });
  mockStartUpload.mockReset();
  mockFinishUpload.mockReset();
  mockClosed.mockReset();
});

afterEach(() => jest.useRealTimers());

/** Lets the waits between tries of a part pass without the test waiting for them. */
async function settle<T>(work: Promise<T>): Promise<T> {
  let done = false;
  const guarded = work.finally(() => {
    done = true;
  });
  guarded.catch(() => undefined);
  while (!done) {
    await jest.advanceTimersByTimeAsync(1000);
  }
  return guarded;
}

describe('partRange', () => {
  it('cuts a file into parts of one size, and the last is what is left', () => {
    expect(partRange(1, 4, 10)).toEqual([0, 4]);
    expect(partRange(2, 4, 10)).toEqual([4, 8]);
    expect(partRange(3, 4, 10)).toEqual([8, 10]);
    expect(partRange(1, 4, 3)).toEqual([0, 3]);
  });
});

describe('bytesSent', () => {
  it('is the file minus the parts that are still missing', () => {
    expect(bytesSent([1, 2, 3], 4, 10)).toBe(0);
    expect(bytesSent([3], 4, 10)).toBe(8);
    expect(bytesSent([2], 4, 10)).toBe(6);
    expect(bytesSent([], 4, 10)).toBe(10);
  });
});

describe('uploadVideo', () => {
  it('sends every missing part to its address and then says the video is whole', async () => {
    mockStartUpload.mockResolvedValue(plan(1, 2, 3));
    mockFinishUpload.mockResolvedValue(video('UPLOADED'));
    const puts = store();
    const progress: number[] = [];

    const uploaded = await settle(uploadVideo(ID, FILE, (now) => progress.push(now.sentBytes)));

    expect(uploaded.status).toBe('UPLOADED');
    expect(mockStartUpload).toHaveBeenCalledWith(ID, { source: 'CAMERA', contentType: 'video/mp4', sizeBytes: 10 });
    expect(puts).toEqual([
      { url: 'https://store.example/part-1', body: '0123' },
      { url: 'https://store.example/part-2', body: '4567' },
      { url: 'https://store.example/part-3', body: '89' },
    ]);
    expect(progress).toEqual([0, 4, 8, 10]);
    expect(mockClosed).toHaveBeenCalledTimes(1);
  });

  it('goes on where an earlier try stopped', async () => {
    mockStartUpload.mockResolvedValue(plan(3));
    mockFinishUpload.mockResolvedValue(video('UPLOADED'));
    const puts = store();
    const progress: number[] = [];

    await settle(uploadVideo(ID, FILE, (now) => progress.push(now.sentBytes)));

    expect(puts.map((put) => put.body)).toEqual(['89']);
    expect(progress).toEqual([8, 10]);
  });

  it('tries a part again when the connection drops or the store stumbles', async () => {
    mockStartUpload.mockResolvedValue(plan(1));
    mockFinishUpload.mockResolvedValue(video('UPLOADED'));
    const puts = store('offline', 503, 200);

    await settle(uploadVideo(ID, { ...FILE, sizeBytes: 4 }));

    expect(puts).toHaveLength(3);
    expect(mockFinishUpload).toHaveBeenCalledTimes(1);
  });

  it('gives up a part after three tries, and leaves the rest for the next call', async () => {
    mockStartUpload.mockResolvedValue(plan(1, 2, 3));
    const puts = store('offline', 'offline', 'offline');

    await expect(settle(uploadVideo(ID, FILE))).rejects.toThrow('Network request failed');

    expect(puts).toHaveLength(3);
    expect(mockFinishUpload).not.toHaveBeenCalled();
    expect(mockClosed).toHaveBeenCalledTimes(1);
  });

  it('asks for new addresses when the store no longer takes the old ones', async () => {
    mockStartUpload.mockResolvedValueOnce(plan(1, 2, 3)).mockResolvedValueOnce(plan(2, 3));
    mockFinishUpload.mockResolvedValue(video('UPLOADED'));
    // The first part goes through, then the addresses have run out.
    const puts = store(200, 403, 200, 200);

    await settle(uploadVideo(ID, FILE));

    expect(mockStartUpload).toHaveBeenCalledTimes(2);
    expect(puts.map((put) => put.body)).toEqual(['0123', '4567', '4567', '89']);
  });

  it('sends what the backend finds missing when the video turns out not to be whole', async () => {
    mockStartUpload.mockResolvedValueOnce(plan(1, 2, 3)).mockResolvedValueOnce(plan(2));
    mockFinishUpload
      .mockRejectedValueOnce(new ApiError('Not every part has arrived yet.', 409, 'req-1', 'upload_incomplete'))
      .mockResolvedValueOnce(video('UPLOADED'));
    const puts = store();

    await settle(uploadVideo(ID, FILE));

    expect(puts.map((put) => put.body)).toEqual(['0123', '4567', '89', '4567']);
  });

  it('does not go on when the backend refuses the file', async () => {
    mockStartUpload.mockRejectedValue(new ApiError('A video can be 400 MB at most.', 400, 'req-2', 'video_too_large'));
    const puts = store();

    await expect(settle(uploadVideo(ID, FILE))).rejects.toThrow('A video can be 400 MB at most.');
    expect(puts).toHaveLength(0);
  });
});
