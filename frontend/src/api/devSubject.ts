/** localStorage key of the dev-only guest subject. */
export const DEV_SUBJECT_KEY = 'hm.devSubject';

/**
 * The guest subject this browser plays as before the BFF exists (M3). Created once and kept, so a
 * reload continues the same player. Only dev builds call it.
 */
export function devSubject(storage: Storage, newId: () => string): string {
  let subject = storage.getItem(DEV_SUBJECT_KEY);
  if (!subject) {
    subject = `guest:${newId()}`;
    storage.setItem(DEV_SUBJECT_KEY, subject);
  }
  return subject;
}
