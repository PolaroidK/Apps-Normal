const { test, after } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { spawnSync } = require('node:child_process');

assert.equal(process.env.SOLVEX_INTEGRATION_TESTS, 'local');
assert.equal(process.env.GCLOUD_PROJECT, 'demo-solvex-rules-test');
for (const [name, expected] of Object.entries({
  FIRESTORE_EMULATOR_HOST: '127.0.0.1:8080',
  FIREBASE_AUTH_EMULATOR_HOST: '127.0.0.1:9099',
  FIREBASE_STORAGE_EMULATOR_HOST: '127.0.0.1:9199',
})) assert.equal(process.env[name], expected, name);

const functions = require('../../index');
const { getApp, deleteApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const { getStorage } = require('firebase-admin/storage');
const db = getFirestore();
const auth = getAuth();
after(() => deleteApp(getApp()));

const createUser = async (id, role = 'user') => {
  const user = await auth.createUser({ uid: id, email: `${id}@example.test`, password: 'Local-Test-12345' });
  await db.collection('users').doc(id).set({ uid: id, email: user.email, role });
  return user;
};

test('Admin-14-Module laden alle vorhandenen Backend-Funktionen', () => {
  for (const name of ['notifyNewApp', 'notifyAppUpdate', 'updateAppRatingSummary', 'deleteUserAccount', 'syncAdminClaim', 'syncUserAreas', 'syncAppAreaMembers', 'moveAppFilesOnAreaChange', 'createUserInvitation', 'inspectUserInvitation', 'acceptUserInvitation', 'listUserInvitations', 'manageUserInvitation']) {
    assert.equal(typeof functions[name]?.run, 'function', name);
  }
});

test('Admin-Claim wird gesetzt und entzogen, andere Claims bleiben erhalten', async () => {
  const user = await createUser('sdk-role');
  await auth.setCustomUserClaims(user.uid, { areas: ['vorhanden'], marker: 'erhalten' });
  await functions.syncAdminClaim.run({ params: { uid: user.uid }, data: { after: { exists: true, data: () => ({ role: 'admin' }) } } });
  assert.equal((await auth.getUser(user.uid)).customClaims.admin, true);
  await functions.syncAdminClaim.run({ params: { uid: user.uid }, data: { after: { exists: true, data: () => ({ role: 'user' }) } } });
  const claims = (await auth.getUser(user.uid)).customClaims;
  assert.equal(claims.admin, undefined);
  assert.deepEqual(claims.areas, ['vorhanden']);
  assert.equal(claims.marker, 'erhalten');
});

test('Bereichsfreigabe wird in Firestore und Auth gesetzt und wieder entfernt', async () => {
  const user = await createUser('sdk-areas');
  const area = db.collection('appAreas').doc('sdk-bereich');
  await area.set({ name: 'SDK-Bereich', memberEmails: [user.email] });
  const event = { params: { uid: user.uid }, data: { after: { exists: true, data: () => ({ email: user.email }) } } };
  await functions.syncUserAreas.run(event);
  assert.deepEqual((await db.collection('users').doc(user.uid).get()).data().areas, ['sdk-bereich']);
  assert.deepEqual((await auth.getUser(user.uid)).customClaims.areas, ['sdk-bereich']);
  await area.update({ memberEmails: [] });
  await functions.syncUserAreas.run(event);
  assert.deepEqual((await db.collection('users').doc(user.uid).get()).data().areas, []);
  assert.equal((await auth.getUser(user.uid)).customClaims.areas, undefined);
});

test('Bewertungen werden über das echte Firestore-SDK zusammengefasst', async () => {
  const app = db.collection('apps').doc('sdk-rating');
  await app.set({ appName: 'SDK-Test', areaId: '' });
  for (const [id, rating] of [['eins', 5], ['zwei', 3], ['ungueltig', 8]]) await app.collection('ratings').doc(id).set({ rating });
  await functions.updateAppRatingSummary.run({ params: { appId: app.id } });
  const result = (await app.get()).data();
  assert.equal(result.ratingCount, 2);
  assert.equal(result.averageRating, 4);
  assert.equal(typeof result.ratingUpdatedAt.toMillis(), 'number');
});

test('Kontolöschung prüft Rollen und entfernt Auth-Konto sowie Nutzerdokument', async () => {
  const admin = await createUser('sdk-admin', 'admin');
  const target = await createUser('sdk-delete');
  await db.collection('adminUserLabels').doc(target.uid).set({ name: 'Interner Testname' });
  await assert.rejects(functions.deleteUserAccount.run({ data: { userId: target.uid } }), { code: 'unauthenticated' });
  await assert.rejects(functions.deleteUserAccount.run({ auth: { uid: target.uid }, data: { userId: admin.uid } }), { code: 'permission-denied' });
  await assert.rejects(functions.deleteUserAccount.run({ auth: { uid: admin.uid }, data: { userId: admin.uid } }), { code: 'failed-precondition' });
  assert.deepEqual(await functions.deleteUserAccount.run({ auth: { uid: admin.uid }, data: { userId: target.uid } }), { success: true });
  assert.equal((await db.collection('users').doc(target.uid).get()).exists, false);
  assert.equal((await db.collection('adminUserLabels').doc(target.uid).get()).exists, false);
  await assert.rejects(auth.getUser(target.uid), { code: 'auth/user-not-found' });
});

test('Einladung bleibt ohne SMTP nutzbar, wird genau einmal eingelöst und legt ein Konto an', async () => {
  const admin = await createUser('sdk-invite-admin', 'admin');
  await db.collection('apps').doc('sdk-solvex').set({ packageName: 'de.solvex.store', appName: 'Solvex', areaId: '', apkUrl: 'https://firebasestorage.googleapis.com/v0/b/demo-solvex-rules-test.appspot.com/o/apks%2Fsolvex.apk?alt=media', version: '2.5' });
  await assert.rejects(functions.createUserInvitation.run({ auth: { uid: 'sdk-role' }, data: { email: 'neu@example.test' } }), { code: 'permission-denied' });
  const result = await functions.createUserInvitation.run({ auth: { uid: admin.uid }, data: { email: 'Eingeladen@example.test', displayName: 'Testkonto', expiresInDays: 3 } });
  assert.equal(result.mailStatus, 'failed');
  const token = new URL(result.invitationUrl).hash.slice('#token='.length);
  const ref = db.collection('invitations').doc(result.invitationId);
  assert.equal((await ref.get()).data().tokenHash, crypto.createHash('sha256').update(token).digest('hex'));
  await assert.rejects(functions.inspectUserInvitation.run({ data: { invitationId: ref.id, token: 'falsch' } }), { code: 'not-found' });
  assert.equal((await functions.inspectUserInvitation.run({ data: { invitationId: ref.id, token } })).displayName, 'Testkonto');
  const accepted = await functions.acceptUserInvitation.run({ data: { invitationId: ref.id, token, password: 'Lokales-Passwort-123' } });
  assert.equal(accepted.success, true);
  const user = await auth.getUserByEmail('eingeladen@example.test');
  assert.equal((await db.collection('users').doc(user.uid).get()).data().role, 'user');
  assert.equal((await ref.get()).data().status, 'accepted');
  assert.equal((await ref.get()).data().tokenHash, undefined);
  await assert.rejects(functions.acceptUserInvitation.run({ data: { invitationId: ref.id, token, password: 'Lokales-Passwort-123' } }));
  assert.ok((await functions.listUserInvitations.run({ auth: { uid: admin.uid } })).invitations.some(x => x.invitationId === ref.id || x.id === ref.id));
});

test('Storage-8-SDK speichert, liest und löscht Dateigenerationen am lokalen Emulator', async () => {
  const bucket = getStorage().bucket();
  const file = bucket.file('apks/sdk-test.apk');
  const bytes = Buffer.from('PK\x03\x04local-sdk-apk');
  await file.save(bytes, { resumable: false, metadata: { contentType: 'application/vnd.android.package-archive' } });
  const [metadata] = await file.getMetadata();
  assert.equal(Number(metadata.size), bytes.length);
  const [download] = await bucket.file(file.name, { generation: metadata.generation }).download();
  assert.deepEqual(download, bytes);
  await file.delete();
  assert.equal((await file.exists())[0], false);
});

test('Verwaltungsskripte bleiben ladbar; Bereichsaudit schreibt im Standardmodus nichts', async () => {
  for (const file of ['audit-app-owners.js', 'audit-app-areas.js']) {
    const result = spawnSync(process.execPath, [require.resolve('../../scripts/' + file), '--help'], { encoding: 'utf8', env: process.env });
    assert.equal(result.status, 0, `${file}: ${result.stderr}`);
  }
  const ref = db.collection('apps').doc('sdk-dry-run');
  await ref.set({ appName: 'Nur Prüfung' });
  const result = spawnSync(process.execPath, [require.resolve('../../scripts/audit-app-areas.js'), '--project', process.env.GCLOUD_PROJECT], { encoding: 'utf8', env: process.env });
  assert.ok([0, 2].includes(result.status), result.stderr);
  assert.equal((await ref.get()).data().areaId, undefined);
});
