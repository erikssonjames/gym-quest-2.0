import { useMutation } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import { RECORDS } from '@/records/keys';

import { saveExport } from './export-file';

const ME = ['me'] as const;

/**
 * What an account says on its way in when it has not said it yet: how old the person is, once,
 * and that they agree to the terms in force. The answer is the account, which opens the app.
 */
export function useGiveConsent() {
  return useMutation({
    mutationFn: async (input: { birthDate?: string; termsVersion: string }) =>
      unwrap(await api.POST('/api/v1/me/consent', { body: input })),
    onSuccess: (me) => queryClient.setQueryData(ME, me),
  });
}

/** Tells HeroWeight what the player weighs. `consent` has to be true the first time. */
export function useSetBodyweight() {
  return useMutation({
    mutationFn: async (input: { kg: number; consent: boolean }) =>
      unwrap(await api.PUT('/api/v1/me/bodyweight', { body: input })),
    onSuccess: (me) => {
      queryClient.setQueryData(ME, me);
      // The records say how many times the player's weight a lift is.
      return queryClient.invalidateQueries({ queryKey: RECORDS });
    },
  });
}

/** Takes the weight back. The backend erases it at once. */
export function useRemoveBodyweight() {
  return useMutation({
    mutationFn: async () => unwrap(await api.DELETE('/api/v1/me/bodyweight')),
    onSuccess: (me) => {
      queryClient.setQueryData(ME, me);
      return queryClient.invalidateQueries({ queryKey: RECORDS });
    },
  });
}

/**
 * Fetches everything HeroWeight keeps about the account and hands it to the player as a file. The
 * document is taken as text: the app has no use for what is in it.
 */
export function useDownloadMyData() {
  return useMutation({
    mutationFn: async () => {
      const text = unwrap(await api.GET('/api/v1/me/export', { parseAs: 'text' })) as unknown as string;
      await saveExport(`heroweight-data-${new Date().toISOString().slice(0, 10)}.json`, text);
    },
  });
}
