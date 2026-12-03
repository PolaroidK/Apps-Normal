import assert from 'node:assert/strict';
import { writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { resolve } from 'node:path';
import { build, preview } from 'vite';
import { chromium } from '@playwright/test';

// Die Entwicklungsansicht glättet andere Modulimporte als der Produktionsbuild.
// Deshalb die echte Seite mit derselben Vite-Konfiguration gebündelt prüfen.
// Nur Firebase wird durch feste Daten ersetzt; es gibt keine Backend-Zugriffe.
const root = fileURLToPath(new URL('../../', import.meta.url));
const outDir = resolve(root, '../../../build/solvex/ratings-check');
const entry = '\0ratings-production-entry';
const service = '\0ratings-production-service';
await build({
  root,
  plugins: [{
    name: 'ratings-production-fixture',
    enforce: 'pre',
    resolveId(source, importer) {
      if (source === entry) return entry;
      if (source === '../services/firebaseService' && importer?.endsWith('/pages/Ratings.jsx')) return service;
    },
    load(id) {
      if (id === service) return `
        const empty = new URLSearchParams(location.search).get('case') === 'empty';
        const subscribe = (data, callback) => {
          let active = true;
          queueMicrotask(() => { if (active) callback(data); });
          return () => { active = false; };
        };
        export const subscribeToApps = callback => subscribe([
          { id: 'ratings-fixture', appName: 'Bewertungs-Testapp', iconUrl: 'data:image/svg+xml,<svg xmlns="http://www.w3.org/2000/svg"/>' }
        ], callback);
        export const subscribeToRatings = callback => subscribe(empty ? [] : [
          { id: 'fixture-user', appId: 'ratings-fixture', rating: 4,
            improvementText: 'Übersichtlicher und zuverlässig.', displayName: 'Testperson', email: 'feedback@example.test',
            updatedAt: { toDate: () => new Date('2026-11-12T12:00:00Z'), toMillis: () => 1794484800000 } }
        ], callback);
      `;
      if (id === entry) return `
        import React from 'react';
        import { createRoot } from 'react-dom/client';
        import { ThemeProvider, CssBaseline } from '@mui/material';
        import Ratings from ${JSON.stringify(resolve(root, 'src/pages/Ratings.jsx').replaceAll('\\', '/'))};
        import createTheme from ${JSON.stringify(resolve(root, 'src/theme.js').replaceAll('\\', '/'))};
        const mode = new URLSearchParams(location.search).get('mode') || 'light';
        createRoot(document.getElementById('root')).render(
          React.createElement(ThemeProvider, { theme: createTheme(mode) },
            React.createElement(CssBaseline), React.createElement(Ratings)));
      `;
    },
  }],
  build: { outDir, rollupOptions: { input: entry, output: { entryFileNames: 'ratings-check.js' } } },
});
await writeFile(resolve(outDir, 'index.html'), '<!doctype html><html lang="de"><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Bewertungsprüfung</title><div id="root"></div><script type="module" src="/ratings-check.js"></script></html>');
const server = await preview({ root, build: { outDir }, preview: { host: '127.0.0.1', port: 5186, strictPort: true } });
let browser;
try {
  browser = await chromium.launch({ headless: true });
  const cases = [];
  for (const mode of ['light', 'dark']) {
    for (const viewport of [{ width: 1440, height: 1000 }, { width: 390, height: 844 }]) {
      for (const state of ['filled', 'empty']) {
        const page = await browser.newPage({ viewport });
        const errors = [];
        const external = [];
        page.on('pageerror', error => errors.push(error.message));
        await page.route('**/*', route => {
          const url = new URL(route.request().url());
          if (url.hostname === '127.0.0.1' || url.protocol === 'data:') return route.continue();
          external.push(url.origin);
          return route.abort();
        });
        await page.goto(`http://127.0.0.1:5186/?mode=${mode}&case=${state}`);
        await page.getByRole('heading', { name: 'Bewertungen', exact: true }).waitFor({ timeout: 10000 }).catch(error => {
          throw new Error(`Bewertungsseite nicht sichtbar: ${errors.join('; ') || error.message}`);
        });
        if (state === 'filled') {
          await page.getByText('Übersichtlicher und zuverlässig.', { exact: true }).waitFor();
          assert.equal(await page.getByText('Bewertungs-Testapp', { exact: true }).count(), 2);
          assert.ok(await page.getByText('4/5', { exact: true }).isVisible());
        } else {
          await page.getByText('Noch keine Bewertungen vorhanden', { exact: true }).waitFor();
        }
        assert.deepEqual(errors, []);
        assert.deepEqual(external, []);
        if (state === 'filled') await page.screenshot({ path: resolve(outDir, `ratings-${mode}-${viewport.width}.png`), fullPage: true });
        cases.push({ mode, width: viewport.width, state });
        await page.close();
      }
    }
  }
  console.log(JSON.stringify({ ratingsProductionCases: cases, passed: cases.length }));
} finally {
  await browser?.close();
  await new Promise((resolve, reject) => server.httpServer.close(error => error ? reject(error) : resolve()));
}
