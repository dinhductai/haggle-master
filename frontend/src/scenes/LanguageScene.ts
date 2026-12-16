import Phaser from 'phaser';
import { LOCALES, setLocale, t } from '../i18n/i18n';
import { browserLocale, saveLocale } from '../state/settings';
import { el } from '../ui/dom';
import { showScreen } from '../ui/screen';
import { goTo } from '../ui/transition';

/** Only on the very first visit: pick Vietnamese or English. */
export class LanguageScene extends Phaser.Scene {
  constructor() {
    super('LanguageScene');
  }

  create(): void {
    const suggested = browserLocale(navigator.languages);
    setLocale(suggested);
    showScreen(this, () => [
      el('div', { className: 'centered wood language' }, [
        el('h1', { className: 'title', text: t('language.title') }),
        ...LOCALES.map((locale) =>
          el('button', {
            className: locale === suggested ? 'plate' : 'wood',
            text: t(`language.${locale}`),
            attrs: locale === suggested ? { autofocus: '' } : {},
            onClick: () => {
              saveLocale(localStorage, locale);
              setLocale(locale);
              goTo(this, 'TitleScene');
            },
          }),
        ),
      ]),
    ]);
  }
}
