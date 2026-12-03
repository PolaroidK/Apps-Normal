import assert from 'node:assert/strict';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { resolve, basename } from 'node:path';
import { createRequire } from 'node:module';
import { chromium } from '@playwright/test';
import { build, preview } from 'vite';

assert.equal(process.env.SOLVEX_INTEGRATION_TESTS, 'local');
assert.equal(process.env.GCLOUD_PROJECT, 'demo-solvex-rules-test');
const root = fileURLToPath(new URL('../../', import.meta.url));
const evidence = resolve(root, '../../../build/solvex/followup-verification');
const require = createRequire(new URL('../../../firebase/functions/package.json', import.meta.url));
const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const demo = process.env.GCLOUD_PROJECT;
const adminApp = initializeApp({ projectId: demo }, 'browser-fixtures');
const db = getFirestore(adminApp);
const adminAuth = getAuth(adminApp);
const email = 'browser-admin@example.test';
const password = 'Browser-Test-12345';
await adminAuth.createUser({ uid: 'browser-admin', email, password });
await adminAuth.setCustomUserClaims('browser-admin', { admin: true });
await db.collection('users').doc('browser-admin').set({ role: 'admin', email, areas: [] });
await adminAuth.createUser({ uid: 'browser-user', email: 'browser-user@example.test', password });
await db.collection('users').doc('browser-user').set({ role: 'user', email: 'browser-user@example.test', areas: [] });
await adminAuth.createUser({ uid: 'browser-user-twin', email: 'browser-twin@example.test', password });
await db.collection('users').doc('browser-user-twin').set({ role: 'user', email: 'browser-twin@example.test', areas: [] });
await db.collection('adminUserLabels').doc('browser-user-twin').set({ name: 'Jörg Prüfung' });
await db.collection('appAreas').doc('legacy-pending-area').set({ name: 'Vorregistrierung erhalten', memberEmails: ['legacy-freigabe@example.test'], ownerUid: 'browser-admin', ownerEmail: email });
await db.collection('apps').doc('browser-solvex').set({ packageName: 'de.solvex.store', appName: 'Solvex', areaId: '', version: '2.5', versionCode: 31, apkUrl: `https://firebasestorage.googleapis.com/v0/b/${demo}.appspot.com/o/apks%2Fsolvex.apk?alt=media` });

Object.assign(process.env, {
  VITE_FIREBASE_API_KEY: 'demo-only-key',
  VITE_FIREBASE_AUTH_DOMAIN: `${demo}.firebaseapp.com`,
  VITE_FIREBASE_PROJECT_ID: demo,
  VITE_FIREBASE_STORAGE_BUCKET: `${demo}.appspot.com`,
  VITE_FIREBASE_MESSAGING_SENDER_ID: '1234567890',
  VITE_FIREBASE_APP_ID: '1:1234567890:web:localtest',
  VITE_FIREBASE_MEASUREMENT_ID: 'G-LOCALTEST',
  VITE_FIREBASE_EMULATORS: 'true',
});
// Echter Produktionsbuild mit echten Emulator-SDKs. Der nur hier eingebundene
// Einstieg macht Servicefunktionen für die bestehenden Browserprüfungen erreichbar.
const outDir = resolve(root, '../../../build/solvex/admin-directory-dashboard');
await build({ root, build: { outDir }, plugins: [{
  name: 'local-client-check-entry',
  enforce: 'pre',
  transform(code, id) {
    if (!id.replaceAll('\\', '/').endsWith('/src/firebase.js')) return;
    // Ausschließlich in diesem isolierten Testbundle die echten SDKs an die
    // Emulatoren binden. Der produktive Emulator-Ausschluss bleibt unverändert.
    const guard = "import.meta.env.DEV && import.meta.env.VITE_FIREBASE_EMULATORS === 'true'";
    assert.ok(code.includes(guard));
    return code.replace(guard, "import.meta.env.VITE_FIREBASE_EMULATORS === 'true'");
  },
  transformIndexHtml: { order: 'pre', handler: () => [{
    tag: 'script', attrs: { type: 'module' }, children: `
      import * as service from '/src/services/firebaseService.js';
      import { db } from '/src/firebase.js';
      import { doc, getDocFromServer } from 'firebase/firestore';
      window.__solvexLocalCheck = { service, readPrivateName: () => getDocFromServer(doc(db, 'adminUserLabels', 'browser-user')) };
    `,
  }] },
}] });
const server = await preview({ root, build: { outDir }, preview: { host: '127.0.0.1', port: 5184, strictPort: true } });
let browser;
let page;
const pageErrors = [];
const externalRequests = [];
const browserConsoleErrors = [];
const failedResponses = [];
const reactWarnings = [];
const result = {};
try {
  await mkdir(evidence, { recursive: true });
  browser = await chromium.launch({ headless: true });
  const context = await browser.newContext({ viewport: { width: 1440, height: 1000 } });
  await context.route('**/*', async route => {
    const url = new URL(route.request().url());
    if (['127.0.0.1', 'localhost'].includes(url.hostname) || ['data:', 'blob:'].includes(url.protocol)) return route.continue();
    if (!['fonts.googleapis.com', 'fonts.gstatic.com'].includes(url.hostname)) externalRequests.push(url.origin + url.pathname);
    return route.abort();
  });
  page = await context.newPage();
  page.on('pageerror', error => pageErrors.push(error.message));
  page.on('console', message => {
    if (message.type() === 'error') browserConsoleErrors.push(message.text());
    if (/Maximum update depth|Too many re-renders/.test(message.text())) reactWarnings.push(message.text());
  });
  page.on('response', response => { if (response.status() >= 400) failedResponses.push({ url: response.url().split('?')[0], status: response.status() }); });
  let booted = false;
  const go = async path => {
    if (!booted) {
      booted = true;
      return page.goto(`http://127.0.0.1:5184${path}`);
    }
    await page.evaluate(path => {
      history.pushState({}, '', path);
      dispatchEvent(new PopStateEvent('popstate'));
    }, path);
  };
  await go('/apps');
  await page.getByLabel(/^E-Mail-Adresse/).fill(email);
  await page.getByLabel(/^Passwort/).fill('falsches-Passwort');
  await page.getByRole('button', { name: 'Anmelden', exact: true }).click();
  await page.getByText('Anmeldung fehlgeschlagen. Bitte prüfe deine Zugangsdaten.').waitFor();
  result.wrongPasswordRejected = true;
  await page.getByLabel(/^Passwort/).fill(password);
  await page.getByRole('button', { name: 'Anmelden', exact: true }).click();
  await page.waitForURL('**/apps');
  await page.getByRole('button', { name: 'Abmelden', exact: true }).first().waitFor();
  await page.reload();
  await page.getByRole('button', { name: 'Abmelden', exact: true }).first().waitFor();
  result.loginAndReload = true;

  for (const path of ['/web-apps', '/windows-apps', '/bereiche', '/ratings', '/users', '/wartung', '/einladungen', '/apps']) {
    await go(path);
    await page.getByRole('button', { name: 'Abmelden', exact: true }).first().waitFor();
    assert.notEqual(new URL(page.url()).pathname, '/login', path);
  }
  result.adminRoutes = 8;

  await go('/users');
  const userRow = page.getByTestId('user-row-browser-user');
  await userRow.getByRole('button', { name: 'Internen Namen bearbeiten', exact: true }).click();
  let nameDialog = page.getByRole('dialog');
  await nameDialog.getByLabel('Interner Name', { exact: true }).fill('Jörg Prüfung');
  await nameDialog.getByRole('button', { name: 'Speichern', exact: true }).click();
  await nameDialog.waitFor({ state: 'hidden' });
  await userRow.getByText('Jörg Prüfung', { exact: true }).waitFor();
  assert.ok(!(await userRow.innerText()).includes('@'), 'Mit internem Namen ist die E-Mail zunächst vollständig verborgen.');
  assert.equal((await db.collection('adminUserLabels').doc('browser-user').get()).data().name, 'Jörg Prüfung');
  const publicProfile = (await db.collection('users').doc('browser-user').get()).data();
  assert.equal(publicProfile.adminName, undefined);
  assert.equal((await adminAuth.getUser('browser-user')).displayName, undefined);
  await page.reload();
  await page.getByTestId('user-row-browser-user').getByText('Jörg Prüfung', { exact: true }).waitFor();
  result.internalAdminNameSavedAndReloaded = true;

  await go('/bereiche');
  await page.getByRole('button', { name: 'Bereich anlegen', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel(/^Name/).fill('Browser-Testbereich');
  await dialog.getByLabel('Beschreibung', { exact: true }).fill('Änderungen mit echten Umlauten prüfen.');
  const picker = dialog.getByRole('combobox', { name: 'Vorhandene Nutzer auswählen', exact: true });
  await picker.fill('Jörg Prüfung');
  const duplicateOptions = page.getByRole('option').filter({ hasText: 'Jörg Prüfung' });
  await duplicateOptions.first().waitFor();
  assert.equal(await duplicateOptions.count(), 2);
  for (const option of await duplicateOptions.all()) {
    const text = await option.innerText();
    assert.ok(text.includes('ID '), 'Gleiche Namen werden über die Kontokennung unterschieden.');
    assert.ok(!text.includes('@'), 'Keine E-Mail in benannten Auswahloptionen.');
  }
  await page.getByRole('option', { name: 'Jörg Prüfung · ID browser-user', exact: true }).click();
  await picker.press('Escape');
  for (const mode of ['light', 'dark']) {
    await page.emulateMedia({ colorScheme: mode });
    for (const width of [1440, 390]) {
      await page.setViewportSize({ width, height: width === 390 ? 844 : 1000 });
      assert.ok(await dialog.getByText('Jörg Prüfung · ID browser-user', { exact: true }).isVisible());
      const bounds = await dialog.boundingBox();
      assert.ok(bounds.x >= 0 && bounds.x + bounds.width <= width, 'Der Bereichsdialog passt in die Ansicht.');
      await page.screenshot({ path: resolve(evidence, `area-picker-${mode}-${width}.png`), animations: 'disabled' });
    }
  }
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.emulateMedia({ colorScheme: 'light' });
  await dialog.getByRole('button', { name: 'Speichern', exact: true }).click();
  await page.getByRole('heading', { name: 'Browser-Testbereich', exact: true }).waitFor();
  assert.equal((await db.collection('appAreas').where('name', '==', 'Browser-Testbereich').get()).size, 1);
  const newArea = (await db.collection('appAreas').where('name', '==', 'Browser-Testbereich').get()).docs[0];
  assert.deepEqual(newArea.data().memberEmails, ['browser-user@example.test']);
  result.areaCreatedThroughUi = true;

  const legacyCard = page.getByRole('heading', { name: 'Vorregistrierung erhalten', exact: true }).locator('xpath=ancestor::div[contains(@class,"MuiPaper-root")]');
  await legacyCard.getByRole('button', { name: 'Bearbeiten', exact: true }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Speichern', exact: true }).click();
  await page.getByRole('dialog').waitFor({ state: 'hidden' });
  assert.deepEqual((await db.collection('appAreas').doc('legacy-pending-area').get()).data().memberEmails, ['legacy-freigabe@example.test']);
  result.legacyAreaPermissionsPreserved = true;

  result.serviceCrudAndStorage = await page.evaluate(async () => {
    const { service } = window.__solvexLocalCheck;
    const app = await service.saveApp({ appName: 'Browser-APK', packageName: 'test.browser', areaId: '', version: '1.0', versionCode: 1 });
    await service.saveApp({ appName: 'Browser-APK geändert', version: '1.1' }, app.id);
    await new Promise((resolve, reject) => {
      const stop = service.subscribeToApps(apps => {
        if (apps.some(x => x.id === app.id && x.appName === 'Browser-APK geändert')) { stop(); resolve(); }
      }, reject);
    });
    const file = new File([new Uint8Array([80, 75, 3, 4, 42])], 'browser-test.apk', { type: 'application/vnd.android.package-archive' });
    const url = await new Promise((resolve, reject) => service.uploadFile(file, 'apks', () => {}, resolve, reject));
    if (!url.startsWith('http://127.0.0.1:9199/')) throw new Error('Storage außerhalb des Emulators');
    const blob = await service.downloadStorageUrlAsBlob(url);
    if (blob.size !== 5) throw new Error('Dateiinhalt beschädigt');
    await service.deleteAssetUrl(url);
    await service.deleteApp({ id: app.id });
    await new Promise((resolve, reject) => {
      const stop = service.subscribeToApps(apps => {
        if (!apps.some(x => x.id === app.id)) { stop(); resolve(); }
      }, reject);
    });
    return true;
  });

  await go('/einladungen');
  await page.getByRole('button', { name: 'Einladen', exact: true }).click();
  const invite = page.getByRole('dialog');
  await invite.getByLabel(/^E-Mail/).fill('browser-einladung@example.test');
  await invite.getByLabel(/^Name/).fill('Browser-Einladung');
  await invite.getByRole('button', { name: 'Einladung erstellen', exact: true }).click();
  await page.getByRole('dialog').getByRole('heading', { name: 'Einladung', exact: true }).waitFor();
  assert.equal((await db.collection('invitations').where('email', '==', 'browser-einladung@example.test').get()).size, 1);
  result.callableInvitationThroughUi = true;

  await go('/apps');
  await page.getByRole('button', { name: 'Neue App hinzufügen' }).click();
  const appForm = page.getByRole('dialog', { name: 'Neue App hinzufügen' });
  await appForm.getByLabel(/Galaxy Watch Support/).check();
  await appForm.getByText('Watch APK auswählen', { exact: true }).waitFor();
  assert.equal(await appForm.getByText('Nur für Watch-User sichtbar', { exact: true }).count(), 0);
  await appForm.getByRole('button', { name: 'Abbrechen', exact: true }).click();
  await appForm.waitFor({ state: 'hidden' });
  result.watchUploadNeedsNoVisibilityToggle = true;
  await page.addScriptTag({ url: '/vendor/app-info-parser.min.js' });
  result.apkImports = [];
  const gradleProperties = await readFile(resolve(root, '../gradle.properties'), 'utf8');
  const expectedVersion = /^release\.versionName=(.+)$/m.exec(gradleProperties)?.[1]?.trim();
  const expectedCode = /^release\.versionCode=(\d+)$/m.exec(gradleProperties)?.[1];
  assert.ok(expectedVersion && expectedCode, 'Produktversion für die APK-Prüfung fehlt.');
  for (const module of ['App', 'Watch']) {
    // Kleine, nicht installierbare Parser-Fixtures stammen aus aktuellen Debug-APKs.
    const override = module === 'App' ? process.env.SOLVEX_TEST_APP_APK : process.env.SOLVEX_TEST_WATCH_APK;
    assert.ok(override, 'Parser-Fixtures aus den aktuellen Debug-APKs erzeugen und beide Pfade über SOLVEX_TEST_APP_APK und SOLVEX_TEST_WATCH_APK angeben.');
    const path = resolve(override);
    const parsed = await page.evaluate(async ({ base64, name }) => {
      const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));
      const parser = new window.AppInfoParser(new File([bytes], name));
      const metadata = await parser.parse();
      const entries = await new Promise((resolve, reject) => parser.parser.unzip.getEntries((error, entries) => error ? reject(error) : resolve(entries)));
      const names = entries.map(x => x.filename);
      const assets = await parser.parser.getEntries(['assets/changelog.txt', 'assets/store-icon.png', 'assets/store-description.txt'], 'blob');
      return { packageName: metadata.package, version: metadata.versionName, versionCode: metadata.versionCode, changelog: names.includes('assets/changelog.txt'), screenshots: names.filter(n => n.startsWith('assets/store-screenshots/')).length, iconBytes: assets['assets/store-icon.png']?.size || 0, changelogBytes: assets['assets/changelog.txt']?.size || 0, descriptionBytes: assets['assets/store-description.txt']?.size || 0 };
    }, { base64: (await readFile(path)).toString('base64'), name: basename(path) });
    assert.equal(parsed.packageName, 'de.solvex.store');
    assert.equal(parsed.version, expectedVersion);
    assert.equal(Number(parsed.versionCode), Number(expectedCode));
    result.apkImports.push({ module, ...parsed });
    if (module === 'App') assert.ok(parsed.changelog && parsed.changelogBytes > 0 && parsed.iconBytes > 0 && parsed.screenshots > 0 && parsed.descriptionBytes > 0);
    else {
      // Die Watch-Debug-APK liefert keine Store-Inhalte; Changelog und
      // Beschreibung führt die Handy-App. Der Import darf daran nicht scheitern.
      assert.equal(parsed.changelog, false);
      assert.equal(parsed.iconBytes, 0);
      assert.equal(parsed.screenshots, 0);
    }
  }
  await page.screenshot({ path: resolve(evidence, 'dashboard-desktop.png') });
  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole('button', { name: 'Abmelden', exact: true }).filter({ visible: true }).first().click();
  await page.getByLabel(/^E-Mail-Adresse/).waitFor();
  await page.getByLabel(/^E-Mail-Adresse/).fill('browser-user@example.test');
  await page.getByLabel(/^Passwort/).fill(password);
  await page.getByRole('button', { name: 'Anmelden', exact: true }).click();
  await page.waitForURL('**/windows-apps');
  await page.getByText('Du bist noch für keinen Windows-Bereich freigeschaltet. Wende dich an die Administration.', { exact: true }).waitFor();
  result.privateNameDeniedForNormalUser = await page.evaluate(async () => {
    try {
      await window.__solvexLocalCheck.readPrivateName();
      return false;
    } catch (error) {
      return error.code === 'permission-denied';
    }
  });
  assert.equal(result.privateNameDeniedForNormalUser, true);
  assert.ok(!(await page.locator('body').innerText()).includes('Jörg Prüfung'));
  await go('/users');
  await page.waitForURL('**/windows-apps');
  await page.reload();
  await page.getByText('Du bist noch für keinen Windows-Bereich freigeschaltet. Wende dich an die Administration.', { exact: true }).waitFor();
  assert.deepEqual(reactWarnings, []);
  result.mobileAndNonAdminRouteProtection = true;
  await page.screenshot({ path: resolve(evidence, 'dashboard-mobile.png') });
  assert.deepEqual(pageErrors, []);
  assert.deepEqual(externalRequests, []);
  result.pageErrors = pageErrors;
  result.externalRequests = externalRequests;
  result.reactWarnings = reactWarnings;
  console.log(JSON.stringify(result));
} finally {
  await mkdir(evidence, { recursive: true });
  if (page) {
    await page.screenshot({ path: resolve(evidence, 'browser-last-state.png') }).catch(() => {});
    const lastContent = await page.content().catch(() => null);
    if (lastContent !== null) await writeFile(resolve(evidence, 'browser-last-state.html'), lastContent);
  }
  await writeFile(resolve(evidence, 'web-browser-result.json'), JSON.stringify({ ...result, pageErrors, externalRequests, reactWarnings, browserConsoleErrors, failedResponses }, null, 2));
  await browser?.close();
  await new Promise(resolve => server.httpServer.close(resolve));
  await deleteApp(adminApp);
}
