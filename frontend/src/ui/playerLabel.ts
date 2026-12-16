import type { PlayerView } from '../api/types';
import { t } from '../i18n/i18n';

/** Who is playing: "Guest 4821" (in the current language) or the account name of a user. */
export function playerLabel(player: PlayerView): string {
  if (player.kind === 'USER') {
    return player.displayName ?? t('player.account');
  }
  return t('player.guest', { tag: player.guestTag ?? '' });
}
