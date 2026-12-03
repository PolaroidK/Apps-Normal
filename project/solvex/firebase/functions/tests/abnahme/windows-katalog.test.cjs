const { test, after } = require('node:test');
const assert = require('node:assert/strict');
assert.equal(process.env.SOLVEX_INTEGRATION_TESTS, 'local');
assert.equal(process.env.GCLOUD_PROJECT, 'demo-solvex-rules-test');
for (const key of ['FIRESTORE_EMULATOR_HOST', 'FIREBASE_AUTH_EMULATOR_HOST', 'FIREBASE_STORAGE_EMULATOR_HOST']) assert.match(process.env[key] || '', /^127\.0\.0\.1:/);
const handlers = require('../../index');
const { getApp, deleteApp } = require('firebase-admin/app');
const { getFirestore } = require('firebase-admin/firestore');
const { getStorage } = require('firebase-admin/storage');
const { getAuth } = require('firebase-admin/auth');
const { createWindowsCatalog, CATEGORIES } = require('../../windowsCatalog');
const db = getFirestore();
const bucket = getStorage().bucket();
const admin = { uid: 'win-sdk-admin', token: { email: 'win-sdk-admin@example.test' } };
let entryId;
const form = { name: 'Windows-Werkzeug', version: '1.0', category: 'Entwicklung', areaId: 'win-sdk-area', description: 'Synthetisches Testprogramm.' };
const request = (data, auth = admin) => ({ auth, data });
after(() => deleteApp(getApp()));

test('Windows-Fixtures anlegen und Kategorien zwischen Web und Backend abgleichen', async () => {
  const frontend = await import('../../../../web/src/services/catalogCategories.js');
  assert.deepEqual(CATEGORIES, frontend.CATEGORIES);
  await db.collection('users').doc(admin.uid).set({ role: 'admin', email: admin.token.email });
  await db.collection('windowsAreas').doc(form.areaId).set({ name: 'Windows-Testteam', memberEmails: [] });
  await bucket.file('windows/sdk-win.zip').save(Buffer.from('PK\x03\x04WINDOWS'), { resumable: false,
    metadata: { metadata: { ownerUid: admin.uid, originalName: 'Werkzeug.zip', firebaseStorageDownloadTokens: 'alter-freigabetoken' } } });
});
test('Windows-Verwaltung weist fremde Rollen, fehlende Zuordnung und ungültige Dateien ab', async () => {
  await assert.rejects(handlers.saveWindowsAppEntry.run({ data: form }), { code: 'unauthenticated' });
  await db.collection('users').doc('win-sdk-user').set({ role: 'user' });
  await assert.rejects(handlers.saveWindowsAppEntry.run(request(form, { uid: 'win-sdk-user' })), { code: 'permission-denied' });
  for (const changes of [{ areaId: '' }, { areaId: 'fehlt' }, { version: '' }, { category: 'unbekannt' }, { archivePath: 'apks/fremd.apk' }]) {
    await assert.rejects(handlers.saveWindowsAppEntry.run(request({ ...form, archivePath: 'windows/sdk-win.zip', ...changes })));
  }
});
test('Zuordnung bestätigt Datei, entzieht alte URL-Tokens und ist bei Wiederholung idempotent', async () => {
  const input = { ...form, archivePath: 'windows/sdk-win.zip' };
  const result = await handlers.saveWindowsAppEntry.run(request(input));
  entryId = result.id;
  const entry = (await db.collection('windowsApps').doc(entryId).get()).data();
  assert.equal(entry.areaId, form.areaId);
  assert.equal(entry.areaName, 'Windows-Testteam');
  assert.equal(entry.version, '1.0'); assert.equal(entry.catalogReady, true);
  assert.equal(entry.archiveUrl, undefined); assert.equal(entry._catalogMutation, undefined);
  const [metadata] = await bucket.file(entry.archivePath).getMetadata();
  assert.equal(metadata.metadata.windowsAreaId, form.areaId);
  assert.equal(metadata.metadata.windowsCatalogReady, 'true');
  assert.ok(!metadata.metadata.firebaseStorageDownloadTokens);
  const oldLink = `http://${process.env.FIREBASE_STORAGE_EMULATOR_HOST}/v0/b/${bucket.name}/o/${encodeURIComponent(entry.archivePath)}?alt=media&token=alter-freigabetoken`;
  assert.equal((await fetch(oldLink)).status, 403);
  assert.equal((await handlers.saveWindowsAppEntry.run(request(input))).id, entryId);
});
test('Bestehende Windows-Datei kann ohne Neu-Upload einem anderen Bereich zugeordnet werden', async () => {
  await db.collection('windowsAreas').doc('win-sdk-other').set({ name: 'Anderes Windows-Team', memberEmails: [] });
  await handlers.saveWindowsAppEntry.run(request({ ...form, id: entryId, areaId: 'win-sdk-other', version: '1.1' }));
  const [metadata] = await bucket.file('windows/sdk-win.zip').getMetadata();
  assert.equal(metadata.metadata.windowsAreaId, 'win-sdk-other');
  assert.equal((await db.collection('windowsApps').doc(entryId).get()).data().version, '1.1');
  await assert.rejects(handlers.deleteWindowsAreaEntry.run(request({ id: 'win-sdk-other' })), { code: 'failed-precondition' });
});
test('Fremde Datei wird auch nach abgelehntem Speichern nicht verändert', async () => {
  const file = bucket.file('windows/fremder-upload.zip');
  await file.save(Buffer.from('nicht anfassen'), { resumable: false, metadata: { metadata: { ownerUid: 'anderer-admin', marker: 'erhalten' } } });
  await assert.rejects(handlers.saveWindowsAppEntry.run(request({ ...form, archivePath: file.name })), { code: 'permission-denied' });
  assert.deepEqual((await file.getMetadata())[0].metadata, { ownerUid: 'anderer-admin', marker: 'erhalten' });
});
test('Alteintrag bleibt erhalten und wird erst bei ausdrücklicher Zuordnung freigegeben', async () => {
  const file = bucket.file('windows/legacy.exe');
  await file.save(Buffer.from('MZ-legacy'), { resumable: false, metadata: { metadata: { firebaseStorageDownloadTokens: 'legacy-token' } } });
  await db.collection('windowsApps').doc('win-sdk-legacy').set({ name: 'Altbestand', ownerUid: 'original-admin', ownerEmail: 'original@example.test',
    archiveUrl: `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodeURIComponent(file.name)}?alt=media&token=legacy-token` });
  await handlers.saveWindowsAppEntry.run(request({ ...form, id: 'win-sdk-legacy' }));
  const data = (await db.collection('windowsApps').doc('win-sdk-legacy').get()).data();
  assert.equal(data.archivePath, file.name); assert.equal(data.ownerUid, 'original-admin'); assert.equal(data.archiveUrl, undefined);
  assert.ok(!(await file.getMetadata())[0].metadata.firebaseStorageDownloadTokens);
});
test('Parallele Bearbeitung desselben Eintrags wird abgewehrt', async () => {
  await db.collection('windowsApps').doc(entryId).update({ _catalogMutation: 'anderer-lauf' });
  await assert.rejects(handlers.saveWindowsAppEntry.run(request({ ...form, id: entryId })), { code: 'aborted' });
  await db.collection('windowsApps').doc(entryId).update({ _catalogMutation: require('firebase-admin/firestore').FieldValue.delete() });
});
test('Fehler beim Katalogschreiben stellt Dateirechte wieder her und erhält Datei und Eintrag', async () => {
  const { createWindowsCatalog } = require('../../windowsCatalog');
  let transactions = 0;
  const faultyDb = { collection: name => db.collection(name), runTransaction: fn => {
    transactions += 1;
    if (transactions === 3) return Promise.reject(new Error('Synthetischer Schreibfehler'));
    return db.runTransaction(fn);
  } };
  const catalog = createWindowsCatalog({ db: faultyDb, bucket });
  await assert.rejects(catalog.save(request({ ...form, id: entryId })), /Synthetischer Schreibfehler/);
  const data = (await db.collection('windowsApps').doc(entryId).get()).data();
  assert.equal(data.areaId, 'win-sdk-other'); assert.equal(data._catalogMutation, undefined);
  assert.equal((await bucket.file(data.archivePath).getMetadata())[0].metadata.windowsAreaId, 'win-sdk-other');
});
test('Ersetzen entzieht Zugriff auf alte Datei; Löschen bereinigt Katalog und Datei', async () => {
  const file = bucket.file('windows/neue-version.exe');
  await file.save(Buffer.from('MZ-new'), { resumable: false, metadata: { metadata: { ownerUid: admin.uid, originalName: 'Neu.exe' } } });
  await handlers.saveWindowsAppEntry.run(request({ ...form, id: entryId, archivePath: file.name, version: '1.2' }));
  assert.equal((await bucket.file('windows/sdk-win.zip').exists())[0], false);
  await handlers.deleteWindowsAppEntry.run(request({ id: entryId }));
  assert.equal((await db.collection('windowsApps').doc(entryId).get()).exists, false);
  assert.equal((await file.exists())[0], false);
  await handlers.deleteWindowsAreaEntry.run(request({ id: 'win-sdk-other' }));
  assert.equal((await db.collection('windowsAreas').doc('win-sdk-other').get()).exists, false);
});
test('Windows-Mitgliedschaften und Android-Freischaltungen bleiben getrennt; Umbenennen und Entzug werden nachgeführt', async () => {
  const user = await getAuth().createUser({ uid: 'win-sdk-member', email: 'win-sdk-member@example.test' });
  await db.collection('users').doc(user.uid).set({ email: user.email, role: 'user' });
  await db.collection('appAreas').doc('win-sdk-android').set({ name: 'Android', memberEmails: [user.email] });
  const area = db.collection('windowsAreas').doc(form.areaId);
  await area.update({ memberEmails: [user.email], name: 'Umbenanntes Windows-Team' });
  const event = { params: { areaId: form.areaId }, data: { before: { exists: true, data: () => ({ name: 'Windows-Testteam', memberEmails: [] }) }, after: { exists: true, data: () => ({ name: 'Umbenanntes Windows-Team', memberEmails: [user.email] }) } } };
  await handlers.syncWindowsAreaMembers.run(event);
  const profile = (await db.collection('users').doc(user.uid).get()).data();
  assert.deepEqual(profile.areas, ['win-sdk-android']); assert.deepEqual(profile.windowsAreas, [form.areaId]);
  assert.deepEqual((await getAuth().getUser(user.uid)).customClaims.windowsAreas, [form.areaId]);
  assert.equal((await db.collection('windowsApps').doc('win-sdk-legacy').get()).data().areaName, 'Umbenanntes Windows-Team');
  await area.update({ memberEmails: [] });
  await handlers.syncWindowsAreaMembers.run({ ...event, data: { before: event.data.after, after: { exists: true, data: () => ({ name: 'Umbenanntes Windows-Team', memberEmails: [] }) } } });
  const claims = (await getAuth().getUser(user.uid)).customClaims;
  assert.equal(claims.windowsAreas, undefined); assert.deepEqual(claims.areas, ['win-sdk-android']);
});

test('Windows-Neuupload mit gleichem Dateinamen und anderer Version aktualisiert denselben Eintrag', async () => {
  for (const version of ['1.0', '1.1']) {
    const file = bucket.file(`windows/version-test-${version}.exe`);
    await file.save(Buffer.from('MZ-' + version), { resumable: false, metadata: { metadata: { ownerUid: admin.uid, originalName: `Versionswerkzeug_${version}.exe` } } });
    const saved = await handlers.saveWindowsAppEntry.run(request({ ...form, name: 'Versionswerkzeug', version, archivePath: file.name }));
    if (version === '1.0') entryId = saved.id;
    else assert.equal(saved.id, entryId);
  }
  assert.equal((await bucket.file('windows/version-test-1.0.exe').exists())[0], false);
  assert.equal((await bucket.file('windows/version-test-1.1.exe').exists())[0], true);
  assert.equal((await db.collection('windowsApps').where('name', '==', 'Versionswerkzeug').get()).size, 1);
});

test('App- und Wear-Updates löschen jeweils nur ihre ersetzte Datei und erhalten die andere Variante', async () => {
  const pkg = 'test.catalog.versions';
  const app = db.collection('apps').doc('release-version-test');
  const url = path => `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodeURIComponent(path)}?alt=media&token=test`;
  for (const path of ['apks/Test_1.0_APP.apk', 'apks/Test_1.1_APP.apk', 'apks/Test_1.0_WATCH.apk', 'apks/Test_1.1_WATCH.apk']) await bucket.file(path).save(Buffer.from(path), { resumable: false });
  await app.set({ appName: 'Versionstest', packageName: pkg, apkUrl: url('apks/Test_1.0_APP.apk'), apkFileName: 'Test_1.0_APP.apk', wearApkUrl: url('apks/Test_1.0_WATCH.apk'), ownerUid: admin.uid, ownerEmail: admin.token.email, areaId: 'test-only' });
  const saved = await handlers.saveCatalogAppEntry.run(request({ packageName: pkg, version: '1.1', apkUrl: url('apks/Test_1.1_APP.apk'), apkFileName: 'Test_1.1_APP.apk', wearApkUrl: '' }));
  assert.equal(saved.id, app.id);
  assert.equal((await bucket.file('apks/Test_1.0_APP.apk').exists())[0], false);
  assert.equal((await bucket.file('apks/Test_1.0_WATCH.apk').exists())[0], true);
  assert.equal((await app.get()).data().wearApkUrl, url('apks/Test_1.0_WATCH.apk'));
  await handlers.saveCatalogAppEntry.run(request({ id: app.id, wearApkUrl: url('apks/Test_1.1_WATCH.apk'), wearVersion: '1.1' }));
  assert.equal((await bucket.file('apks/Test_1.0_WATCH.apk').exists())[0], false);
  assert.equal((await bucket.file('apks/Test_1.1_APP.apk').exists())[0], true);
  assert.equal((await db.collection('apps').where('packageName', '==', pkg).get()).size, 1);
});

test('Löschfehler bleiben dauerhaft vorgemerkt; Wiederholung entfernt die Altdatei und schützt gemeinsam verwendete Dateien', async () => {
  const { queueReplacedFiles, flushCleanup } = require('../../catalogReleases');
  const paths = ['apks/retry-old.apk', 'icons/shared-release.png'];
  for (const path of paths) await bucket.file(path).save(Buffer.from('fixture'), { resumable: false });
  const url = path => `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodeURIComponent(path)}?alt=media`;
  await db.collection('apps').doc('shared-image-test').set({ iconUrl: url(paths[1]) });
  await db.runTransaction(async tx => queueReplacedFiles(tx, db, bucket.name, { apkUrl: url(paths[0]), iconUrl: url(paths[1]) }, {}));
  const failed = await flushCleanup(db, { name: bucket.name, file: () => ({ delete: async () => { const error = new Error('Synthetischer Ausfall'); error.code = 503; throw error; } }) }, paths);
  assert.equal(failed.cleanupPending, true);
  assert.ok((await db.collection('catalogFileCleanup').get()).size > 0);
  await flushCleanup(db, bucket, paths);
  assert.equal((await bucket.file(paths[0]).exists())[0], false);
  assert.equal((await bucket.file(paths[1]).exists())[0], true);
  await db.collection('apps').doc('shared-image-test').delete();
});
