/** Colour wash over the market: a colour and how strongly it covers the scene. */
export interface Light {
  colour: number;
  alpha: number;
}

const SUNRISE = 7 * 60 + 30;
const NOON = 12 * 60;
const SUNSET = 17 * 60 + 30;
const DARK = 18 * 60 + 30;

/**
 * Light for the game clock and the weather (F4-05). Trips happen 06:30-08:30 or 16:30-18:30,
 * so there is no midday slot: harsh sun comes from SUNNY weather, which strengthens the wash.
 */
export function marketLight(clock: number, weather: string): Light {
  const base: Light =
    clock < SUNRISE
      ? { colour: 0xffc0a0, alpha: 0.12 } // early morning, pink and soft
      : clock < NOON
        ? { colour: 0xfff2b0, alpha: 0.06 } // full morning
        : clock < SUNSET
          ? { colour: 0xff9a40, alpha: 0.12 } // afternoon
          : clock < DARK
            ? { colour: 0xff6a30, alpha: 0.18 } // sunset
            : { colour: 0x2a2a6a, alpha: 0.3 }; // late: mom is waiting in the dark
  if (weather === 'RAINY') return { colour: 0x5a6a80, alpha: base.alpha + 0.1 };
  if (weather === 'SUNNY' && clock >= SUNRISE && clock < DARK) {
    return { ...base, alpha: base.alpha + 0.06 };
  }
  return base;
}
