/**
 * Pixel art served from GAME_ART_DIR (outside git) under /assets/art/. `game/manifest.json` is written
 * by design/art-generator/sprites.py and says how to cut each sheet and where a sprite's feet are.
 */
export const ART_BASE = '/assets/art/game/';
export const ART_MANIFEST_URL = `${ART_BASE}manifest.json`;

export interface SheetInfo {
  file: string;
  frameWidth: number;
  frameHeight: number;
  /** The feet point in frame pixels: sprites are placed by where they stand. */
  anchorX: number;
  anchorY: number;
  frames: string[];
}

export interface LayerInfo {
  file: string;
  width: number;
  height: number;
}

interface Spot {
  x: number;
  feetY: number;
}

export interface ArtManifest {
  sheets: Record<string, SheetInfo>;
  layers: Record<string, LayerInfo>;
  /**
   * roadY: where the motorbike's wheels touch the road (F4-05); shoppers: people standing in the
   * aisles (F4-07). Art drawn before those milestones has neither.
   */
  market: {
    sellerFeetAboveFloor: number;
    roadY?: number;
    shoppers?: { sheet: string; x: number; feetY: number; flip: boolean }[];
  };
  court: {
    scale: number;
    judge: Spot;
    kid: Spot;
    seller: Spot;
    cats: { feetY: number; xs: number[] };
  };
}

export interface ArtFiles {
  images: { key: string; url: string }[];
  sheets: { key: string; url: string; frameWidth: number; frameHeight: number }[];
}

/** Texture keys equal manifest names, such as `market-back` or `sellers/ba-tu`. */
export function artFiles(manifest: ArtManifest): ArtFiles {
  return {
    images: Object.entries(manifest.layers).map(([key, layer]) => ({
      key,
      url: ART_BASE + layer.file,
    })),
    sheets: Object.entries(manifest.sheets).map(([key, sheet]) => ({
      key,
      url: ART_BASE + sheet.file,
      frameWidth: sheet.frameWidth,
      frameHeight: sheet.frameHeight,
    })),
  };
}

/** Frame number of a named frame, such as `walk2` in `kid`. */
export function frameIndex(manifest: ArtManifest, sheet: string, frame: string): number {
  const index = manifest.sheets[sheet]?.frames.indexOf(frame) ?? -1;
  if (index < 0) {
    throw new Error(`No frame ${frame} in sheet ${sheet}`);
  }
  return index;
}

/**
 * Phaser origin that puts the sprite's feet at its x, y. Phaser mirrors a flipped sprite inside its
 * frame, so the feet move to the mirrored column; `flipped` moves the origin with them.
 */
export function feetOrigin(sheet: SheetInfo, flipped = false): { x: number; y: number } {
  const x = sheet.anchorX / sheet.frameWidth;
  return { x: flipped ? 1 - x : x, y: sheet.anchorY / sheet.frameHeight };
}

export async function loadArtManifest(fetcher: typeof fetch): Promise<ArtManifest> {
  const response = await fetcher(ART_MANIFEST_URL);
  if (!response.ok) {
    throw new Error(`Cannot load ${ART_MANIFEST_URL}: HTTP ${response.status}`);
  }
  return (await response.json()) as ArtManifest;
}
