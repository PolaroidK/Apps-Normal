import { build } from 'esbuild';
import { mkdir, writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { resolve } from 'node:path';

const root = fileURLToPath(new URL('../', import.meta.url));
const internal = resolve(root, '../../../build/solvex/web');
await mkdir(internal, { recursive: true });
const result = await build({
  absWorkingDir: root,
  entryPoints: ['scripts/apk-parser-entry.cjs'],
  outfile: 'public/vendor/app-info-parser.min.js',
  bundle: true,
  platform: 'browser',
  format: 'iife',
  globalName: 'AppInfoParser',
  target: 'es2020',
  minify: true,
  legalComments: 'inline',
  inject: ['scripts/buffer-shim.js'],
  alias: { path: 'path-browserify' },
  metafile: true,
  banner: { js: '// Solvex APK-Parser: reproduzierbar aus package-lock.json; npm run build:apk-parser.' },
});
await writeFile(resolve(internal, 'apk-parser-inputs.json'), JSON.stringify(result.metafile, null, 2));
