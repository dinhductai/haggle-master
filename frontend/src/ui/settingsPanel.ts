import { app, applySound } from '../app';
import { getLocale, LOCALES, setLocale, t, type MessageKey } from '../i18n/i18n';
import { saveLocale, saveSettings, type Settings } from '../state/settings';
import { el } from './dom';

function update(change: Partial<Settings>): void {
  app.settings = { ...app.settings, ...change };
  saveSettings(localStorage, app.settings);
  applySound(app.settings);
}

function checkbox(label: MessageKey, checked: boolean, onChange: (on: boolean) => void) {
  const input = el('input', { attrs: { type: 'checkbox' } });
  input.checked = checked;
  input.addEventListener('change', () => onChange(input.checked));
  return el('label', { className: 'settings-row' }, [input, t(label)]);
}

/** Language, sound and cheeky mode. Language takes effect at once: every screen redraws. */
export function settingsPanel(onClose: () => void): HTMLElement {
  const languages = el(
    'div',
    { className: 'settings-row' },
    LOCALES.map((locale) =>
      el('button', {
        className: locale === getLocale() ? 'plate' : 'wood',
        text: t(`language.${locale}`),
        attrs: { 'aria-pressed': String(locale === getLocale()) },
        onClick: () => {
          saveLocale(localStorage, locale);
          setLocale(locale);
        },
      }),
    ),
  );

  const volume = el('input', {
    attrs: { type: 'range', min: '0', max: '100', step: '5', 'aria-label': t('settings.volume') },
  });
  volume.value = String(app.settings.volume);
  volume.addEventListener('input', () => update({ volume: Number(volume.value) }));

  return el('div', { className: 'modal-backdrop' }, [
    el(
      'div',
      {
        className: 'paper settings',
        attrs: { role: 'dialog', 'aria-modal': 'true', 'aria-label': t('settings.title') },
      },
      [
        el('h2', { className: 'title', text: t('settings.title') }),
        el('div', { className: 'settings-label', text: t('settings.language') }),
        languages,
        el('label', { className: 'settings-row' }, [t('settings.volume'), volume]),
        checkbox('settings.muted', app.settings.muted, (muted) => update({ muted })),
        checkbox('settings.uncensored', app.settings.uncensored, (uncensored) =>
          update({ uncensored }),
        ),
        el('button', { className: 'plate', text: t('settings.close'), onClick: onClose }),
      ],
    ),
  ]);
}
