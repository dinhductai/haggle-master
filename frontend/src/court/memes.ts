/**
 * Replaceable meme assets (docs/06-frontend.md section 6). The code reads only this manifest, so
 * the pixel placeholder can be swapped for the original meme when testing locally. A null sound is
 * synthesised with Web Audio instead.
 */
export interface MemeManifest {
  laughImage: string;
  laughSound: string | null;
  judgeSlam: string | null;
  beep: string | null;
}

export const MEMES_URL = '/assets/memes/manifest.json';

/** Phaser keys the boot loader gives the meme files. */
export const MEME_KEYS = {
  laughImage: 'meme-laugh',
  laughSound: 'meme-laugh-sound',
  judgeSlam: 'meme-gavel-sound',
  beep: 'meme-beep-sound',
} as const;

export async function loadMemeManifest(fetcher: typeof fetch): Promise<MemeManifest> {
  const response = await fetcher(MEMES_URL);
  if (!response.ok) throw new Error(`Cannot load ${MEMES_URL}: HTTP ${response.status}`);
  return (await response.json()) as MemeManifest;
}
