import { ApiError } from '../api/api';
import { t, type MessageKey } from '../i18n/i18n';

/** The message a player reads for a failed call: by API error code, else the error itself. */
export function errorText(error: unknown): string {
  if (error instanceof ApiError) return t(`error.${error.code}` as MessageKey);
  if (error instanceof Error) return error.message;
  return String(error);
}
