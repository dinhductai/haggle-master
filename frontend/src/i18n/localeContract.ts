/** One way two language files can disagree. */
export type LocaleProblem = string;

type Texts = Readonly<Record<string, string | readonly string[]>>;

const placeholders = (text: string): string =>
  [...text.matchAll(/\{(\w+)\}/g)]
    .map((match) => match[1] ?? '')
    .sort()
    .join(',');

/**
 * Differences between the Vietnamese and English files: missing keys, empty text, a different
 * number of dialogue lines, or different `{placeholders}` (docs/06-frontend.md section 10).
 */
export function compareLocales(vi: Texts, en: Texts): LocaleProblem[] {
  const problems: LocaleProblem[] = [];
  for (const key of Object.keys(vi)) {
    if (!(key in en)) problems.push(`en is missing ${key}`);
  }
  for (const key of Object.keys(en)) {
    if (!(key in vi)) problems.push(`vi is missing ${key}`);
  }
  for (const [key, viValue] of Object.entries(vi)) {
    const enValue = en[key];
    if (enValue === undefined) continue;
    const viLines = typeof viValue === 'string' ? [viValue] : viValue;
    const enLines = typeof enValue === 'string' ? [enValue] : enValue;
    if (typeof viValue !== typeof enValue || viLines.length !== enLines.length) {
      problems.push(`${key} has ${viLines.length} line(s) in vi, ${enLines.length} in en`);
      continue;
    }
    viLines.forEach((viLine, i) => {
      const enLine = enLines[i] ?? '';
      if (!viLine.trim() || !enLine.trim()) problems.push(`${key}[${i}] is empty`);
      if (placeholders(viLine) !== placeholders(enLine)) {
        problems.push(`${key}[${i}] placeholders differ`);
      }
    });
  }
  return problems;
}
