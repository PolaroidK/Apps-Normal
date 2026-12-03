const crypto = require('node:crypto');
const { FieldValue } = require('firebase-admin/firestore');
const { HttpsError } = require('firebase-functions/v2/https');

/** Versionsanteil entfernen, Produktname, Plattformzusatz und Dateityp erhalten. */
const releaseFileKey = name => String(name || '').normalize('NFC').toLowerCase()
  .replace(/^\d{13}_/, '')
  .replace(/^[a-f0-9]{8}-[a-f0-9-]{27}_/, '')
  .replace(/(^|[_\s-])v?\d+(?:\.\d+)+(?:[-.]?(?:alpha|beta|rc)\d*)?(?=[_\s.-]|$)/gi, '$1{version}');

const objectPath = (value, bucketName) => {
  if (typeof value !== 'string' || !value || value === 'pending') return '';
  if (/^(windows|apks|icons|screenshots|restricted)\//.test(value)) return value;
  try {
    const url = new URL(value);
    const match = /^\/v0\/b\/([^/]+)\/o\/(.+)$/.exec(url.pathname);
    return match && decodeURIComponent(match[1]) === bucketName ? decodeURIComponent(match[2]) : '';
  } catch { return ''; }
};

const filePaths = (entry, bucketName) => [...new Set([
  entry.apkUrl, entry.wearApkUrl, entry.iconUrl, entry.archivePath, entry.archiveUrl,
  ...(Array.isArray(entry.screenshots) ? entry.screenshots : []),
  ...(Array.isArray(entry.assets) ? entry.assets : []),
].map(value => objectPath(value, bucketName)).filter(Boolean))];

const cleanupId = path => crypto.createHash('sha256').update(path).digest('hex');
const assertFilesNotDeleting = async (tx, db, bucketName, entry) => {
  for (const path of filePaths(entry, bucketName)) {
    const task = await tx.get(db.collection('catalogFileCleanup').doc(cleanupId(path)));
    if (task.data()?.state === 'deleting') throw new HttpsError('aborted', 'Eine angegebene Altdatei wird bereits entfernt. Bitte den Eintrag neu laden.');
  }
};
const queueReplacedFiles = (tx, db, bucketName, before, after) => {
  const retained = new Set(filePaths(after, bucketName));
  const obsolete = filePaths(before || {}, bucketName).filter(path => !retained.has(path));
  for (const path of obsolete) tx.set(db.collection('catalogFileCleanup').doc(cleanupId(path)), {
    path, queuedAt: FieldValue.serverTimestamp(), attempts: 0,
  }, { merge: true });
  return obsolete;
};

/** Ausschließlich unreferenzierte, ausdrücklich vorgemerkte Dateien entfernen. */
const flushCleanup = async (db, bucket, paths = null) => {
  const tasks = paths
    ? (await Promise.all(paths.map(path => db.collection('catalogFileCleanup').doc(cleanupId(path)).get()))).filter(doc => doc.exists)
    : (await db.collection('catalogFileCleanup').limit(100).get()).docs;
  let pending = 0;
  for (const task of tasks) {
    const path = task.data().path;
    if (objectPath(path, bucket.name) !== path || task.id !== cleanupId(path)) { pending += 1; continue; }
    try {
      const remove = await db.runTransaction(async tx => {
        const latest = await tx.get(task.ref);
        if (!latest.exists) return false;
        const apps = await tx.get(db.collection('apps'));
        const windows = await tx.get(db.collection('windowsApps'));
        const used = [...apps.docs, ...windows.docs].some(doc => filePaths(doc.data(), bucket.name).includes(path));
        if (used) { tx.delete(task.ref); return false; }
        tx.update(task.ref, { state: 'deleting' });
        return true;
      });
      if (!remove) continue;
      await bucket.file(path).delete({ ignoreNotFound: true });
      if (path.startsWith('windows/')) await db.collection('windowsFiles').doc(cleanupId(path)).delete();
      await task.ref.delete();
    } catch (error) {
      pending += 1;
      await task.ref.set({ attempts: FieldValue.increment(1), lastErrorCode: String(error.code || 'unknown'), lastAttemptAt: FieldValue.serverTimestamp() }, { merge: true });
    }
  }
  return { cleanupPending: pending > 0, pending };
};

const saveCatalogApp = async ({ db, bucket }, request) => {
  if (!request.auth?.uid) throw new HttpsError('unauthenticated', 'Bitte anmelden.');
  if ((await db.collection('users').doc(request.auth.uid).get()).data()?.role !== 'admin') throw new HttpsError('permission-denied', 'Nur Administratoren dürfen Anwendungen verwalten.');
  const { id, ...input } = request.data || {};
  if (id && (typeof id !== 'string' || !/^[\w-]{1,128}$/.test(id))) throw new HttpsError('invalid-argument', 'Ungültige App-Kennung.');
  if (!id && !String(input.packageName || '').trim()) throw new HttpsError('invalid-argument', 'Die Paketkennung fehlt.');
  await Promise.all(filePaths(input, bucket.name).map(async path => {
    if (!(await bucket.file(path).exists())[0]) throw new HttpsError('failed-precondition', 'Eine referenzierte Datei fehlt bereits. Bitte neu laden oder erneut hochladen.');
  }));
  const result = await db.runTransaction(async tx => {
    let ref;
    let previous;
    if (id) {
      ref = db.collection('apps').doc(id);
      const snapshot = await tx.get(ref);
      if (!snapshot.exists) throw new HttpsError('not-found', 'Der App-Eintrag existiert nicht mehr.');
      previous = snapshot.data();
    } else {
      const matches = await tx.get(db.collection('apps').where('packageName', '==', input.packageName.trim()).limit(2));
      if (matches.size > 1) throw new HttpsError('failed-precondition', 'Mehrere Einträge besitzen dieselbe Paketkennung. Bitte zuerst die Zuordnung bereinigen.');
      let match = matches.docs[0];
      if (!match && (input.apkFileName || input.wearApkFileName)) {
        const catalog = await tx.get(db.collection('apps'));
        const named = catalog.docs.filter(doc => ['apkFileName', 'wearApkFileName'].some(field =>
          input[field] && doc.data()[field] && releaseFileKey(input[field]) === releaseFileKey(doc.data()[field])));
        if (named.length > 1) throw new HttpsError('failed-precondition', 'Mehrere Einträge passen zum versionsneutralen Dateinamen.');
        match = named[0];
      }
      ref = match ? match.ref : db.collection('apps').doc(cleanupId(input.packageName.trim()).slice(0, 32));
      previous = match?.data() || null;
    }
    if (previous && input.packageName && input.packageName !== previous.packageName) throw new HttpsError('failed-precondition', 'Die bestehende Paketidentität darf nicht geändert werden.');
    const changes = { ...input };
    if (!id && previous) {
      // Ein neuer Handy-Upload darf eine vorhandene Watch-Datei oder Bilder
      // ohne neue entsprechende Eingabe niemals leeren – ebenso umgekehrt.
      for (const field of ['apkUrl', 'apkFileName', 'wearApkUrl', 'wearApkFileName', 'wearPackageName', 'wearVersion', 'wearVersionCode', 'iconUrl', 'iconHash', 'description', 'screenshots', 'screenshotHashes']) {
        if (!changes[field] || (Array.isArray(changes[field]) && !changes[field].length)) delete changes[field];
      }
      if (!changes.areaId && previous.areaId) { delete changes.areaId; delete changes.areaName; }
    }
    const next = { ...(previous || {}), ...changes,
      ownerUid: previous?.ownerUid || request.auth.uid,
      ownerEmail: previous?.ownerEmail || request.auth.token?.email || '',
      updatedAt: FieldValue.serverTimestamp(),
      ...(previous ? {} : { createdAt: FieldValue.serverTimestamp() }),
    };
    await assertFilesNotDeleting(tx, db, bucket.name, next);
    const obsolete = queueReplacedFiles(tx, db, bucket.name, previous, next);
    tx.set(ref, next);
    return { id: ref.id, obsolete };
  });
  const cleaned = await flushCleanup(db, bucket, result.obsolete);
  return { id: result.id, ...cleaned };
};

module.exports = { releaseFileKey, objectPath, filePaths, assertFilesNotDeleting, queueReplacedFiles, flushCleanup, saveCatalogApp };
