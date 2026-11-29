import type { Video } from './api';
import { describeUpload, describeVideo, videoStanding } from './labels';

function video(overrides: Partial<Video>): Video {
  return {
    id: '019ab000-0000-7000-8000-000000000001',
    status: 'READY',
    source: 'CAMERA',
    sizeBytes: 48 * 1024 * 1024,
    underReview: false,
    createdAt: '2026-11-28T10:00:00Z',
    ...overrides,
  };
}

const NOW = new Date(2026, 10, 28, 12);

describe('describeVideo', () => {
  it('says how long it is, where it came from and what date the file carries', () => {
    expect(
      describeVideo(video({ durationMs: 42_300, recordedAt: new Date(2026, 10, 28, 9).toISOString() }), NOW)
    ).toBe('42 s · Recorded for this upload · File dated today');
    expect(
      describeVideo(
        video({ source: 'LIBRARY', durationMs: 95_000, recordedAt: new Date(2026, 9, 3).toISOString() }),
        NOW
      )
    ).toBe('1 min 35 s · Picked from the phone · File dated 3 Oct');
  });

  it('leaves out what it does not know', () => {
    expect(describeVideo(video({ source: 'LIBRARY' }), NOW)).toBe('Picked from the phone');
  });
});

describe('videoStanding', () => {
  it('has nothing to add to a video that can be played', () => {
    expect(videoStanding(video({ status: 'READY' }))).toBeUndefined();
    expect(videoStanding(video({ status: 'APPROVED' }))).toBeUndefined();
    expect(videoStanding(video({ status: 'REJECTED' }))).toBeUndefined();
  });

  it('says why there is nothing to play yet, or any more', () => {
    expect(videoStanding(video({ status: 'CHECKING' }))).toBe('This video is being checked. That takes a moment.');
    expect(videoStanding(video({ status: 'UPLOADING' }))).toBe('This video is still being uploaded.');
    expect(videoStanding(video({ status: 'FAILED', problem: 'This video is longer than a video can be.' }))).toBe(
      'This video is longer than a video can be.'
    );
    expect(videoStanding(null)).toBe('This video is no longer kept.');
  });
});

describe('describeUpload', () => {
  it('counts in megabytes, and never calls a started upload nothing', () => {
    expect(describeUpload(0, 48 * 1024 * 1024)).toEqual({ share: 0, label: '0 of 48 MB' });
    expect(describeUpload(8 * 1024 * 1024, 48 * 1024 * 1024).label).toBe('8 of 48 MB');
    expect(describeUpload(8 * 1024 * 1024, 48 * 1024 * 1024).share).toBeCloseTo(1 / 6);
    expect(describeUpload(300_000, 300_000)).toEqual({ share: 1, label: '1 of 1 MB' });
  });
});
