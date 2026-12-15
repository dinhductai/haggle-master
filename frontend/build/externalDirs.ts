import { createReadStream, statSync } from 'node:fs';
import path from 'node:path';
import type { Connect, Plugin } from 'vite';

/** A URL prefix served from a folder outside the repository. */
export interface Mount {
  prefix: string;
  dir: string | undefined;
  /** Environment variable that sets `dir`, named in the warning when it is missing. */
  envVar: string;
}

const CONTENT_TYPES: Record<string, string> = {
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.mp3': 'audio/mpeg',
  '.ogg': 'audio/ogg',
};

/**
 * The file a request maps to, or null when no mount matches, the mount has no folder, the type is
 * not served, or the path tries to leave the folder.
 */
export function resolveMounted(url: string, mounts: readonly Mount[]): string | null {
  const pathname = decodeURIComponent(url.split('?')[0] ?? '');
  for (const mount of mounts) {
    if (!pathname.startsWith(mount.prefix) || !mount.dir) {
      continue;
    }
    const relative = pathname.slice(mount.prefix.length);
    if (!(path.extname(relative).toLowerCase() in CONTENT_TYPES)) {
      return null;
    }
    const root = path.resolve(mount.dir);
    const file = path.resolve(root, relative);
    return file.startsWith(root + path.sep) ? file : null;
  }
  return null;
}

/**
 * Serves game content and art from folders outside git (docs/plans/M2-ban-choi-duoc.md, choice A),
 * in the dev server and in `vite preview`. Production serves the same folders from Caddy (M4).
 */
export function externalDirs(mounts: readonly Mount[]): Plugin {
  const middleware: Connect.NextHandleFunction = (req, res, next) => {
    const file = resolveMounted(req.url ?? '', mounts);
    if (!file) {
      next();
      return;
    }
    let size: number;
    try {
      const stat = statSync(file);
      if (!stat.isFile()) {
        next();
        return;
      }
      size = stat.size;
    } catch {
      next();
      return;
    }
    res.setHeader('Content-Type', CONTENT_TYPES[path.extname(file).toLowerCase()] ?? '');
    res.setHeader('Content-Length', size);
    res.setHeader('Cache-Control', 'no-cache');
    createReadStream(file).pipe(res);
  };

  return {
    name: 'haggle-master:external-dirs',
    configureServer(server) {
      for (const mount of mounts) {
        if (!mount.dir) {
          server.config.logger.warn(
            `${mount.envVar} is not set: ${mount.prefix} will not be served`,
          );
        }
      }
      server.middlewares.use(middleware);
    },
    configurePreviewServer(server) {
      server.middlewares.use(middleware);
    },
  };
}
