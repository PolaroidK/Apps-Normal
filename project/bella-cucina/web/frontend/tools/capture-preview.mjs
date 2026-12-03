import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { readFile, mkdir } from 'node:fs/promises';
import { extname, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';
import { chromium } from 'playwright';

const root = fileURLToPath(new URL('../../../../../', import.meta.url));
const dist = resolve(root, 'build/bella-cucina/web');
const contentTypes = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css',
  '.png': 'image/png', '.webp': 'image/webp', '.ttf': 'font/ttf', '.txt': 'text/plain' };
const server = createServer(async (request, response) => {
  try {
    const pathname = decodeURIComponent(new URL(request.url, 'http://localhost').pathname);
    if (pathname === '/__fixture') {
      response.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
      response.end('<!doctype html><meta charset="utf-8"><title>Synthetische Testdaten</title>');
      return;
    }
    const file = resolve(dist, '.' + (pathname === '/' ? '/index.html' : pathname));
    if (!file.startsWith(dist + sep)) throw new Error('Pfad außerhalb der Vorschau.');
    response.writeHead(200, { 'Content-Type': (contentTypes[extname(file)] ?? 'application/octet-stream') + '; charset=utf-8' });
    response.end(await readFile(file));
  } catch {
    response.writeHead(404);
    response.end();
  }
});
await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
const origin = `http://127.0.0.1:${server.address().port}`;
let browser;
try {
  browser = await chromium.launch({ channel: 'chrome', headless: true });
  const context = await browser.newContext({ locale: 'de-DE', viewport: { width: 1280, height: 900 } });
  await context.route('**/*', route => {
    const url = new URL(route.request().url());
    return url.origin === origin || url.protocol === 'data:' ? route.continue() : route.abort();
  });
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  await page.goto(origin + '/__fixture');
  const images = await Promise.all(['beispiel_pasta.webp', 'beispiel_auflauf.webp'].map(async name =>
    (await readFile(resolve(root, 'project/bella-cucina/app/src/androidTest/res/drawable', name))).toString('base64')));
  await page.evaluate(async images => {
    const db = await new Promise((resolve, reject) => {
      const request = indexedDB.open('bella-cucina-rezepte', 1);
      request.onupgradeneeded = () => {
        request.result.createObjectStore('rezepte', { keyPath: 'id' });
        request.result.createObjectStore('bilder', { keyPath: 'id' });
      };
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error);
    });
    const tx = db.transaction('rezepte', 'readwrite');
    const recipes = ['Sommerpasta mit Tomaten', 'Kartoffelauflauf mit Gemüse'];
    recipes.forEach((name, index) => tx.objectStore('rezepte').put({
      id: index + 1, name, kategorien: [index === 0 ? 'Pasta' : 'Aufläufe'], portionen: 2, zeit: '25 Minuten', schwierigkeit: 'Einfach',
      zutaten: [index === 0 ? '200 g Nudeln' : '400 g Kartoffeln', '2 Tomaten'], zutatenGruppiert: [], zubereitung: ['Zutaten vorbereiten und kochen.'],
      zubereitungZutaten: [[index === 0 ? '200 g Nudeln' : '400 g Kartoffeln', '2 Tomaten']], tipps: 'Synthetisches Beispiel für die Vorschau.',
      imageUrl: 'data:image/webp;base64,' + images[index],
    }));
    await new Promise((resolve, reject) => { tx.oncomplete = resolve; tx.onerror = () => reject(tx.error); });
    db.close();
  }, images);
  await page.goto(origin);
  await page.getByRole('heading', { name: 'Sommerpasta mit Tomaten' }).waitFor();
  await page.evaluate(async () => { await navigator.serviceWorker.ready; await document.fonts.ready; });
  await page.waitForFunction(async () => {
    const names = await caches.keys();
    const cache = await caches.open(names.find(name => name.startsWith('bella-shell-')));
    return (await cache.keys()).some(request => request.url.endsWith('/licenses/fonts/Poppins-OFL.txt'));
  });
  await context.setOffline(true);
  await page.reload();
  await page.getByRole('heading', { name: 'Sommerpasta mit Tomaten' }).waitFor();
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all(Array.from(document.images, image => image.decode()));
  });
  const cached = await page.evaluate(async () => {
    const names = await caches.keys();
    const cache = await caches.open(names.find(name => name.startsWith('bella-shell-')));
    return (await cache.keys()).map(request => new URL(request.url).pathname);
  });
  assert.equal(cached.filter(name => name.startsWith('/fonts/')).length, 4);
  assert.equal(cached.filter(name => name.startsWith('/licenses/fonts/')).length, 2);
  assert.deepEqual(errors, []);
  const screenshots = resolve(root, process.env.BELLA_PREVIEW_OUTPUT || 'build/bella-cucina/web-preview');
  await mkdir(screenshots, { recursive: true });
  await page.screenshot({ path: resolve(screenshots, 'web-preview.png'), fullPage: true });
  await page.setViewportSize({ width: 390, height: 844 });
  assert(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), 'Mobile Ansicht läuft horizontal über.');
  // Auch unterhalb der Falz müssen Compositing-Effekte vollständig gezeichnet sein.
  await page.setViewportSize({ width: 390, height: await page.evaluate(() => document.documentElement.scrollHeight) });
  await page.reload();
  await page.getByRole('heading', { name: 'Sommerpasta mit Tomaten' }).waitFor();
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all(Array.from(document.images, image => image.decode()));
    await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
  });
  await page.screenshot({ path: resolve(screenshots, 'web-mobile.png'), fullPage: true });
  console.log(JSON.stringify({ offlineReload: true, fonts: 4, licenses: 2, browserErrors: errors,
    screenshot: resolve(screenshots, 'web-preview.png'), externalRequests: 'blockiert' }));
} finally {
  await browser?.close();
  await new Promise(resolve => server.close(resolve));
}
