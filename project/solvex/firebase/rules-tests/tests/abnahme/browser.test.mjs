// Abnahme (Stufe 4): Dashboard und Windows-Katalog im Browser gegen die lokalen Firebase-Emulatoren.
// Ein lokaler HTTP-Adapter ruft die echten onCall-Handler auf; Authentifizierung und Daten stammen aus den
// echten SDKs am Emulator, nicht aus Browser-Mocks. Der Dashboard-Lauf braucht Parser-Fixtures aus den aktuellen
// Debug-APKs (SOLVEX_TEST_APP_APK, SOLVEX_TEST_WATCH_APK; web/tests/hilfen/make-parser-fixtures.py).
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import { createServer } from 'node:http';
import { fileURLToPath } from 'node:url';
import { projectId, setzeEmulatorUmgebung, starte } from '../hilfen/emulator-umgebung.mjs';

const web = fileURLToPath(new URL('../../../../web/', import.meta.url));
const allowed = new Set(['saveCatalogAppEntry', 'saveWindowsAppEntry', 'deleteWindowsAppEntry', 'deleteWindowsAreaEntry', 'createUserInvitation', 'listUserInvitations', 'manageUserInvitation', 'inspectUserInvitation', 'acceptUserInvitation', 'deleteUserAccount', 'checkWebAppStatuses', 'refreshWebAppIcons']);
let adapter;
let admin;

before(async () => {
  setzeEmulatorUmgebung();
  const require = createRequire(new URL('../../../functions/package.json', import.meta.url));
  const handlers = require('../functions/index.js');
  const { getAuth } = require('firebase-admin/auth');
  admin = require('firebase-admin/app');
  adapter = createServer(async (request, response) => {
    response.setHeader('Access-Control-Allow-Origin', 'http://127.0.0.1:5184');
    response.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization, X-Firebase-AppCheck');
    if (request.method === 'OPTIONS') { response.writeHead(204).end(); return; }
    response.setHeader('Content-Type', 'application/json');
    try {
      const [, project, region, name] = request.url.split('/');
      assert.equal(project, projectId);
      assert.equal(region, 'europe-west1');
      assert.ok(allowed.has(name));
      let body = '';
      for await (const chunk of request) { body += chunk; assert.ok(body.length < 1_000_000); }
      const bearer = request.headers.authorization?.replace(/^Bearer /, '');
      const token = bearer ? await getAuth().verifyIdToken(bearer) : null;
      const result = await handlers[name].run({ data: JSON.parse(body).data, auth: token ? { uid: token.uid, token } : undefined });
      response.end(JSON.stringify({ result }));
    } catch (error) {
      response.statusCode = 400;
      response.end(JSON.stringify({ error: { status: String(error.code || 'internal').replaceAll('-', '_').toUpperCase(), message: error.message } }));
    }
  });
  await new Promise(resolve => adapter.listen(5001, '127.0.0.1', resolve));
});

after(async () => {
  adapter?.closeAllConnections();
  await new Promise(resolve => adapter ? adapter.close(resolve) : resolve());
  if (admin?.getApps().length) await admin.deleteApp(admin.getApp());
});

test('Dashboard arbeitet im Browser mit Anmeldung, Einladungen, Katalog und APK-Import', async () => {
  await starte(process.execPath, ['tests/hilfen/firebase-browser.mjs'], web);
});

test('Windows-Katalog arbeitet im Browser mit Bereichen und Programmen', async () => {
  await starte(process.execPath, ['tests/hilfen/windows-browser.mjs'], web);
});
