import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { createHash } from 'node:crypto';
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

export default defineConfig({
  plugins: [react(), {
    name: 'bella-offline-shell',
    generateBundle(_, bundle) {
      const publicDir = fileURLToPath(new URL('./public', import.meta.url));
      const publicFiles = readdirSync(publicDir, { recursive: true })
        .map(String).filter(name => statSync(join(publicDir, name)).isFile()).sort();
      const licenseDir = fileURLToPath(new URL('../../licenses/fonts', import.meta.url));
      const licenses = readdirSync(licenseDir).sort();
      licenses.forEach(name => this.emitFile({ type: 'asset', fileName: `licenses/fonts/${name}`,
        source: readFileSync(join(licenseDir, name), 'utf8') }));
      const dateien = [...new Set(['/', ...licenses.map(name => '/licenses/fonts/' + name),
        ...publicFiles.map(name => '/' + name.replaceAll('\\', '/')),
        ...Object.keys(bundle).filter(name => !name.endsWith('.map')).map(name => '/' + name)])];
      const hash = createHash('sha256').update(JSON.stringify(dateien));
      publicFiles.forEach(name => hash.update(readFileSync(join(publicDir, name))));
      licenses.forEach(name => hash.update(readFileSync(join(licenseDir, name))));
      const version = hash.digest('hex').slice(0, 16);
      this.emitFile({ type: 'asset', fileName: 'sw.js', source: `
const NAME = 'bella-shell-${version}';
const DATEIEN = ${JSON.stringify(dateien)};
self.addEventListener('install', e => e.waitUntil(caches.open(NAME).then(c => c.addAll(DATEIEN)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => k.startsWith('bella-shell-') && k !== NAME).map(k => caches.delete(k)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
 const url = new URL(e.request.url);
 if (e.request.method !== 'GET' || url.origin !== self.location.origin) return;
 if (e.request.mode === 'navigate') { e.respondWith(fetch(e.request).catch(() => caches.open(NAME).then(c => c.match('/')))); return; }
 if (DATEIEN.includes(url.pathname)) e.respondWith(caches.open(NAME).then(c => c.match(e.request, { ignoreVary: true }).then(r => r || fetch(e.request))));
});` });
    },
  }],
  server: { port: 5173 },
  build: {
    outDir: "../../../../build/bella-cucina/web",
    emptyOutDir: true,
    rolldownOptions: {
      output: {
        strictExecutionOrder: true,
        codeSplitting: {
          groups: [{ name: 'vendor', test: /node_modules/, maxSize: 250_000 }],
        },
      },
    },
  },
});
