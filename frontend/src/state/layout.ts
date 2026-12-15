export interface FloorPoint {
  floor: string;
  x: number;
}

/** `content/market-layout.json`, in game pixels (320x180). */
export interface MarketLayout {
  size: { width: number; height: number };
  walkSpeedPxPerMinute: number;
  homeWalkMinutes: number;
  floors: { id: string; feetY: number; xMin: number; xMax: number }[];
  stairs: {
    id: string;
    bottom: FloorPoint;
    top: FloorPoint;
    lengthPx: number;
  }[];
  entrance: FloorPoint;
  stalls: {
    id: string;
    sellerId: string;
    floor: string;
    xMin: number;
    xMax: number;
    standX: number;
    location: string;
    items: string[];
  }[];
}

export const LAYOUT_URL = '/content/market-layout.json';

export async function loadLayout(fetcher: typeof fetch): Promise<MarketLayout> {
  const response = await fetcher(LAYOUT_URL);
  if (!response.ok) {
    throw new Error(`Cannot load ${LAYOUT_URL}: HTTP ${response.status}`);
  }
  return (await response.json()) as MarketLayout;
}
