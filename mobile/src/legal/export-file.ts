import { File, Paths } from 'expo-file-system';
import * as Sharing from 'expo-sharing';

/**
 * Hands the player the file with their data. On a phone it is written where the app keeps what it
 * can make again, and the share sheet takes it from there: to Files, to a mail, to another app.
 * In the browser it is a download (`export-file.web.ts`).
 */
export async function saveExport(name: string, json: string): Promise<void> {
  const file = new File(Paths.cache, name);
  if (file.exists) {
    file.delete();
  }
  file.create();
  await file.write(json);
  await Sharing.shareAsync(file.uri, {
    mimeType: 'application/json',
    UTI: 'public.json',
    dialogTitle: 'Your HeroWeight data',
  });
}
