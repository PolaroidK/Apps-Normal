import { releaseFileKey } from './releaseFiles';
import { auth, db, functions, storage } from '../firebase';
import {
  collection, doc, addDoc, updateDoc, deleteDoc, onSnapshot, serverTimestamp,
  runTransaction, query, where, getDocs, collectionGroup, setDoc
} from 'firebase/firestore';
import {
  ref, uploadBytesResumable, getDownloadURL, deleteObject, getBlob, listAll, getMetadata
} from 'firebase/storage';
import { httpsCallable } from 'firebase/functions';

// Bereiche mit eingeschränktem Zugang
//
// Ein App-Eintrag trägt in `areaId` entweder den leeren Text – dann sehen ihn
// alle – oder die Kennung eines Bereichs. Die Firestore-Regeln filtern nicht:
// Ein Client ohne Admin-Recht, der `apps` ohne Einschränkung liest, bekommt
// einen Fehler statt einer gekürzten Liste. Deshalb fragt er je Bereich einzeln
// ab, für den offenen Bestand mit dem leeren Text.

export const AREA_COLLECTION = 'appAreas';
export const PUBLIC_AREA_ID = '';
export const RESTRICTED_STORAGE_PREFIX = 'restricted';
export const MAINTENANCE_DOCUMENT = 'maintenance';

export const hashMaintenanceAdminUid = async (uid) => {
  const bytes = new TextEncoder().encode(String(uid || ''));
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  return [...new Uint8Array(digest)].map((byte) => byte.toString(16).padStart(2, '0')).join('');
};

export const subscribeToMaintenanceConfig = (callback, onError) => onSnapshot(
  doc(db, 'system', MAINTENANCE_DOCUMENT),
  (snapshot) => callback(snapshot.exists() ? snapshot.data() : { enabled: false }),
  onError
);

export const saveMaintenanceConfig = async (config) => setDoc(
  doc(db, 'system', MAINTENANCE_DOCUMENT),
  {
    enabled: Boolean(config.enabled),
    title: String(config.title || '').trim(),
    message: String(config.message || '').trim(),
    expectedEnd: String(config.expectedEnd || '').trim(),
    allowedAdminHashes: [...new Set(
      (config.allowedAdminHashes || []).map((hash) => String(hash || '').trim()).filter(Boolean)
    )].sort(),
    updatedAt: serverTimestamp(),
  },
  { merge: true }
);

/**
 * Zielordner im Storage für die Dateien eines Eintrags. Dateien eines Bereichs
 * liegen bewusst nicht in `apks`/`icons`/`screenshots`: Dort darf jedes
 * angemeldete Konto lesen.
 */
export const storageFolderForArea = (areaId, defaultFolder) => (
  areaId ? `${RESTRICTED_STORAGE_PREFIX}/${areaId}` : defaultFolder
);

export const subscribeToAppAreas = (callback, onError) => {
  return onSnapshot(collection(db, AREA_COLLECTION), (snapshot) => {
    const areas = snapshot.docs.map(entry => ({ ...entry.data(), id: entry.id }));
    areas.sort((first, second) => (first.name || '').localeCompare(second.name || '', 'de'));
    callback(areas);
  }, onError);
};

export const saveAppArea = async (area, id = null) => {
  // Kleingeschrieben und ohne Dubletten: Die Cloud Function sucht die Adressen
  // mit `array-contains`, und das vergleicht zeichengenau.
  const memberEmails = [...new Set(
    (area.memberEmails || [])
      .map(value => String(value || '').trim().toLowerCase())
      .filter(Boolean)
  )].sort();

  const data = {
    name: String(area.name || '').trim(),
    description: String(area.description || '').trim(),
    memberEmails,
    updatedAt: serverTimestamp(),
  };

  if (id) {
    return updateDoc(doc(db, AREA_COLLECTION, id), data);
  }
  return addDoc(collection(db, AREA_COLLECTION), {
    ...data,
    ownerUid: auth.currentUser?.uid || '',
    ownerEmail: auth.currentUser?.email || '',
    createdAt: serverTimestamp(),
  });
};

export const deleteAppArea = async (id) => {
  return deleteDoc(doc(db, AREA_COLLECTION, id));
};

// App Management
//
// `access` beschreibt, was das angemeldete Konto sehen darf. Ein Admin verwaltet
// den gesamten Katalog und liest ohne Einschränkung; alle anderen bekommen je
// Bereich eine eigene Abfrage, weil die Regeln nicht filtern.
export const subscribeToApps = (callback, onError, access = { isAdmin: true, areas: [] }) => {
  if (access?.isAdmin) {
    return onSnapshot(collection(db, 'apps'), (snapshot) => {
      const apps = snapshot.docs.map(doc => ({ ...doc.data(), id: doc.id }));
      callback(apps);
    }, onError);
  }

  const areaIds = [PUBLIC_AREA_ID, ...(access?.areas || [])];
  const perArea = new Map();

  const unsubscribes = areaIds.map(areaId => onSnapshot(
    query(collection(db, 'apps'), where('areaId', '==', areaId)),
    (snapshot) => {
      perArea.set(areaId, snapshot.docs.map(doc => ({ ...doc.data(), id: doc.id })));
      // Erst melden, wenn jede Abfrage einmal geantwortet hat. Sonst blitzte
      // beim Öffnen kurz eine unvollständige Liste auf.
      if (perArea.size === areaIds.length) {
        callback([...perArea.values()].flat());
      }
    },
    onError
  ));

  return () => unsubscribes.forEach(unsubscribe => unsubscribe());
};

export const saveApp = async (appData, id = null) => {
  const data = { ...appData,
    publisherId: appData.publisherId || '',
    publisherName: appData.publisherName || auth.currentUser?.displayName || auth.currentUser?.email || 'Publisher',
    publisherAvatarUrl: appData.publisherAvatarUrl || '',
  };
  const result = await httpsCallable(functions, 'saveCatalogAppEntry')({ ...data, ...(id ? { id } : {}) });
  return result.data;
};

const deleteStorageUrl = async (url) => {
  if (!url || typeof url !== 'string') return;
  try {
    await deleteObject(ref(storage, url));
  } catch (error) {
    if (error?.code !== 'storage/object-not-found') {
      throw error;
    }
  }
};

export const findAppByPackageName = async (packageName, fileName = '', isWear = false) => {
  if (!packageName) return null;
  const allMatches = new Map();
  for (const field of ['packageName', 'wearPackageName']) {
    const snapshot = await getDocs(query(collection(db, 'apps'), where(field, '==', packageName.trim())));
    for (const doc of snapshot.docs) allMatches.set(doc.id, { ...doc.data(), id: doc.id });
  }
  if (!allMatches.size && fileName) {
    const snapshot = await getDocs(collection(db, 'apps'));
    for (const doc of snapshot.docs) {
      const data = doc.data();
      const name = isWear ? data.wearApkFileName : data.apkFileName;
      if (name && releaseFileKey(name) === releaseFileKey(fileName)) allMatches.set(doc.id, { ...data, id: doc.id });
    }
  }
  if (allMatches.size > 1) throw new Error('Mehrere Einträge passen zu Paket oder Dateiname. Bitte zuerst die Zuordnung bereinigen.');
  const match = [...allMatches.values()][0] || null;
  if (match && ![match.packageName, match.wearPackageName].includes(packageName.trim())) throw new Error('Der Dateiname passt zu einer bestehenden App, die Paketkennung weicht jedoch ab. Die App-Identität wird nicht automatisch geändert.');
  return match;
};

export const replaceApp = async (existingApp, nextAppData) => {
  if (!existingApp?.id) throw new Error('Bestehende App-ID fehlt.');
  const result = await saveApp(nextAppData, existingApp.id);
  return result.cleanupPending ? [{ status: 'rejected', reason: new Error('Die automatische Altdateibereinigung wird wiederholt.') }] : [];
};

export const deleteApp = async (app) => {
  if (!app?.id) {
    throw new Error('App-ID fehlt.');
  }

  const assetUrls = [
    app.apkUrl,
    app.wearApkUrl,
    app.iconUrl,
    ...(Array.isArray(app.screenshots) ? app.screenshots : []),
    ...(Array.isArray(app.assets) ? app.assets : []),
  ].filter(Boolean);

  await runTransaction(db, async (transaction) => {
    const appRef = doc(db, 'apps', app.id);
    transaction.delete(appRef);
  });
  const storageResults = await Promise.allSettled(assetUrls.map(deleteStorageUrl));
  return storageResults;
};

export const deleteAssetUrl = deleteStorageUrl;

export const downloadStorageUrlAsBlob = async (url) => {
  if (!url || typeof url !== 'string') {
    throw new Error('Storage-URL fehlt.');
  }

  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), 15000); // 15 Sek. Timeout

  try {
    const response = await fetch(url, { signal: controller.signal });
    clearTimeout(timeoutId);
    if (!response.ok) throw new Error(`HTTP Fehler: ${response.status}`);
    return await response.blob();
  } catch (fetchError) {
    clearTimeout(timeoutId);
    console.warn('Direkter Fetch fehlgeschlagen oder Timeout, versuche Firebase SDK:', fetchError);

    try {
      const storageRef = ref(storage, url);
      return await getBlob(storageRef);
    } catch (storageError) {
      console.error('Download endgültig fehlgeschlagen:', storageError);
      throw new Error('Das Icon konnte nicht geladen werden (Timeout oder CORS-Fehler).');
    }
  }
};

// User Management
export const subscribeToUsers = (callback, onError) => {
  return onSnapshot(collection(db, 'users'), (snapshot) => {
    const users = snapshot.docs.map(doc => ({ ...doc.data(), id: doc.id }));
    callback(users);
  }, onError);
};

// Namen niemals in users/{uid} speichern: Nutzer dürfen ihr eigenes Profil lesen.
// Dieses Verzeichnis wird ausschließlich für geschützte Admin-Ansichten geladen.
export const subscribeToAdminUsers = (callback, onError) => {
  let users;
  let names;
  let active = true;
  const emit = () => {
    if (active && users && names) {
      callback(users.map(user => ({ ...user, adminName: names.get(user.id) || '' })));
    }
  };
  const stopUsers = subscribeToUsers(data => { users = data; emit(); }, onError);
  const stopNames = onSnapshot(collection(db, 'adminUserLabels'), snapshot => {
    names = new Map(snapshot.docs.map(entry => [entry.id, entry.data().name]));
    emit();
  }, onError);
  return () => { active = false; stopUsers(); stopNames(); };
};

export const saveAdminUserName = async (userId, name) => {
  if (typeof name !== 'string' || name.trim().length > 80) throw new Error('Der interne Name darf höchstens 80 Zeichen enthalten.');
  const target = doc(db, 'adminUserLabels', userId);
  const normalized = name.trim();
  if (!normalized) return deleteDoc(target);
  return setDoc(target, { name: normalized, updatedAt: serverTimestamp(), updatedBy: auth.currentUser?.uid || '' });
};

export const updateUserRole = async (userId, role) => {
  return updateDoc(doc(db, 'users', userId), { role });
};

export const deleteUserAccount = async (userId) => {
  const removeUser = httpsCallable(functions, 'deleteUserAccount');
  return removeUser({ userId });
};

// Ratings
export const subscribeToRatings = (callback, onError) => {
  return onSnapshot(collectionGroup(db, 'ratings'), (snapshot) => {
    const ratings = snapshot.docs.map((ratingDoc) => {
      const appRef = ratingDoc.ref.parent.parent;
      return {
        ...ratingDoc.data(),
        id: ratingDoc.id,
        appId: appRef?.id || '',
      };
    });
    callback(ratings);
  }, onError);
};

export const checkWebAppStatuses = async (urls) => {
  const checkStatuses = httpsCallable(functions, 'checkWebAppStatuses');
  const response = await checkStatuses({ urls });
  return response.data?.results || [];
};

// Storage Cleanup
export const cleanupUnusedStorageFiles = async (onProgress) => {
  console.log('[Cleanup] Starte Analyse ungenutzter Dateien...');
  if (onProgress) onProgress(0, 'App-Verweise prüfen …');

  const appsSnapshot = await getDocs(collection(db, 'apps'));
  const usedUrls = new Set();

  appsSnapshot.docs.forEach(doc => {
    const data = doc.data();
    if (data.iconUrl) usedUrls.add(data.iconUrl);
    if (data.apkUrl) usedUrls.add(data.apkUrl);
    if (data.wearApkUrl) usedUrls.add(data.wearApkUrl);
    if (Array.isArray(data.screenshots)) {
      data.screenshots.forEach(url => usedUrls.add(url));
    }
  });

  console.log(`[Cleanup] Found ${usedUrls.size} used URLs in Firestore.`);
  if (onProgress) onProgress(5, 'Dateien erfassen …');

  // ACHTUNG: Diese Liste MUSS zu den oben gesammelten URLs passen. Gesammelt
  // werden ausschließlich URLs aus der `apps`-Collection, deshalb darf hier auch
  // nur stehen, was von dort referenziert wird.
  //
  // Bewusst NICHT enthalten sind `windows` und `web-app-icons`: Deren Dateien
  // hängen an `windowsApps` beziehungsweise `webApps`. Ein Eintrag hier würde
  // beim nächsten Lauf das Windows-Archiv und alle geholten Web-App-Icons
  // löschen, weil sie in `apps` nicht vorkommen.
  const folders = ['apks', 'icons', 'screenshots'];
  const allItems = [];

  // Zuerst alle Dateien sammeln, um Gesamtanzahl für % zu kennen
  for (const folder of folders) {
    try {
      const folderRef = ref(storage, folder);
      const result = await listAll(folderRef);
      result.items.forEach(item => allItems.push({ item, folder }));
    } catch (err) {
      console.warn(`[Cleanup] Fehler beim Listen von ${folder}:`, err);
    }
  }

  // Die Dateien der Bereiche liegen eine Ebene tiefer, je Bereich in einem
  // eigenen Ordner. Ohne diesen Durchgang bliebe dort jede abgelöste APK für
  // immer liegen, denn `listAll` steigt nicht von selbst hinab.
  try {
    const restrictedRoot = await listAll(ref(storage, RESTRICTED_STORAGE_PREFIX));
    for (const areaFolder of restrictedRoot.prefixes) {
      const result = await listAll(areaFolder);
      result.items.forEach(item => allItems.push({ item, folder: areaFolder.fullPath }));
    }
  } catch (err) {
    console.warn('[Cleanup] Fehler beim Listen der Bereiche:', err);
  }

  const totalItems = allItems.length;
  console.log(`[Cleanup] Insgesamt ${totalItems} Dateien im Storage gefunden.`);

  let deletedCount = 0;
  let totalSavedSpace = 0;

  for (let i = 0; i < totalItems; i++) {
    const { item, folder } = allItems[i];
    const progress = 5 + Math.round((i / totalItems) * 90);
    if (onProgress) onProgress(progress, `Prüfe Datei ${i + 1} von ${totalItems} · ${deletedCount} gelöscht`);

    try {
      const url = await getDownloadURL(item);
      if (!usedUrls.has(url)) {
        const metadata = await getMetadata(item);
        totalSavedSpace += metadata.size || 0;
        if (onProgress) onProgress(progress, `Lösche ungenutzte Datei ${i + 1} von ${totalItems} · ${deletedCount} gelöscht`);
        await deleteObject(item);
        deletedCount++;
        console.log(`[Cleanup] Gelöscht: ${folder}/${item.name}`);
      }
    } catch (err) {
      console.warn(`[Cleanup] Fehler bei Datei ${item.name}:`, err);
    }
  }

  const spaceInMb = (totalSavedSpace / (1024 * 1024)).toFixed(2);
  if (onProgress) onProgress(100, `Fertig! ${deletedCount} Dateien gelöscht.`);

  return { deletedCount, savedSpaceMb: spaceInMb };
};

// Storage
export const uploadFile = (file, folder, onProgress, onComplete, onError) => {
  const currentUser = auth.currentUser;
  if (!currentUser?.uid) {
    onError(new Error('Du bist nicht angemeldet.'));
    return;
  }

  const safeName = file.name.replace(/[^a-zA-Z0-9._-]+/g, '_');
  const fileName = `${crypto.randomUUID()}_${safeName}`;
  const storageRef = ref(storage, `${folder}/${fileName}`);

  currentUser.getIdToken(true).then(() => {
    const uploadTask = uploadBytesResumable(storageRef, file, {
      contentType: file.type || undefined,
      customMetadata: {
        ownerUid: currentUser.uid,
        ownerEmail: currentUser.email || '',
        originalName: file.name,
      },
    });

    uploadTask.on(
      'state_changed',
      (snapshot) => {
        const progress = (snapshot.bytesTransferred / snapshot.totalBytes) * 100;
        onProgress(progress);
      },
      (error) => {
        error.solvexUploadContext = {
          uid: currentUser.uid,
          email: currentUser.email || '',
          bucket: storageRef.bucket,
          fullPath: storageRef.fullPath,
          metadataOwnerUid: currentUser.uid,
        };
        onError(error);
      },
      async () => {
        try {
          const downloadURL = await getDownloadURL(uploadTask.snapshot.ref);
          onComplete(downloadURL);
        } catch (error) {
          error.solvexUploadContext = {
            uid: currentUser.uid,
            email: currentUser.email || '',
            bucket: storageRef.bucket,
            fullPath: storageRef.fullPath,
            metadataOwnerUid: currentUser.uid,
          };
          onError(error);
        }
      }
    );
  }).catch((error) => {
    error.solvexUploadContext = {
      uid: currentUser.uid,
      email: currentUser.email || '',
      bucket: storageRef.bucket,
      fullPath: storageRef.fullPath,
      metadataOwnerUid: currentUser.uid,
    };
    onError(error);
  });
};

// Windows verwendet eigene Bereiche und eigene Freischaltungen.
export const WINDOWS_STORAGE_FOLDER = 'windows';

export const subscribeToWindowsAreas = (callback, onError) => onSnapshot(
  collection(db, 'windowsAreas'),
  snapshot => callback(snapshot.docs.map(entry => ({ ...entry.data(), id: entry.id }))
    .sort((a, b) => (a.name || '').localeCompare(b.name || '', 'de'))), onError
);
export const saveWindowsArea = async (area, id = null) => {
  const data = {
    name: String(area.name || '').trim(), description: String(area.description || '').trim(),
    memberEmails: [...new Set((area.memberEmails || []).map(email => String(email).trim().toLowerCase()).filter(Boolean))].sort(),
    updatedAt: serverTimestamp(),
  };
  if (id) return updateDoc(doc(db, 'windowsAreas', id), data);
  return addDoc(collection(db, 'windowsAreas'), { ...data, ownerUid: auth.currentUser.uid,
    ownerEmail: auth.currentUser.email || '', createdAt: serverTimestamp() });
};
export const deleteWindowsArea = id => httpsCallable(functions, 'deleteWindowsAreaEntry')({ id });

export const subscribeToWindowsApps = (callback, onError, access = {}) => {
  if (access.isAdmin) return onSnapshot(collection(db, 'windowsApps'),
    snapshot => callback(snapshot.docs.filter(entry => entry.data().name).map(entry => ({ ...entry.data(), id: entry.id }))), onError);
  const areaIds = [...new Set((access.windowsAreas || []).filter(id => typeof id === 'string' && id))];
  if (!areaIds.length) { callback([]); return () => {}; }
  const perArea = new Map();
  let active = true;
  const stops = areaIds.map(areaId => onSnapshot(query(collection(db, 'windowsApps'),
    where('catalogReady', '==', true), where('areaId', '==', areaId)), snapshot => {
    if (!active) return;
    perArea.set(areaId, snapshot.docs.map(entry => ({ ...entry.data(), id: entry.id })));
    if (perArea.size === areaIds.length) callback([...perArea.values()].flat());
  }, error => { if (active) { active = false; callback([]); onError?.(error); } }));
  return () => { active = false; stops.forEach(stop => stop()); };
};

export const saveWindowsApp = async (data, id = null) => {
  const response = await httpsCallable(functions, 'saveWindowsAppEntry')({ ...data, ...(id ? { id } : {}) });
  return response.data;
};
export const deleteWindowsApp = async entry => {
  const response = await httpsCallable(functions, 'deleteWindowsAppEntry')({ id: entry.id });
  return response.data;
};

/** Upload bleibt bis zur geprüften Bereichszuordnung für Nutzer gesperrt. */
export const uploadWindowsFile = async (file, onProgress) => {
  const user = auth.currentUser;
  if (!user) throw new Error('Bitte anmelden.');
  await user.getIdToken(true);
  const name = file.name.replace(/[^a-zA-Z0-9._-]+/g, '_');
  const path = `windows/${crypto.randomUUID()}_${name}`;
  const task = uploadBytesResumable(ref(storage, path), file, {
    contentType: file.type || 'application/octet-stream',
    customMetadata: { ownerUid: user.uid, originalName: file.name, windowsCatalogReady: 'false' },
  });
  await new Promise((resolve, reject) => task.on('state_changed',
    state => onProgress(100 * state.bytesTransferred / state.totalBytes), reject, resolve));
  return path;
};

/** Der SDK-Abruf prüft das aktuelle Windows-Bereichsrecht statt eines Freigabelinks. */
export const downloadWindowsApp = async entry => {
  await auth.currentUser?.getIdToken(true);
  const source = entry.archivePath || entry.archiveUrl;
  if (!source) throw new Error('Für diesen Eintrag fehlt die Datei.');
  return getBlob(ref(storage, source));
};

// Web-Anwendungen
//
// Bis zur Einführung der Collection `webApps` stand die Liste als Konstante in
// WebApps.jsx. Ändern und Löschen sind an den Besitz gebunden: Wer einen Eintrag
// angelegt hat, darf ihn auch wieder entfernen.

export const subscribeToWebApps = (callback, onError) => {
  return onSnapshot(collection(db, 'webApps'), (snapshot) => {
    const entries = snapshot.docs.map((entry) => ({ ...entry.data(), id: entry.id }));
    callback(entries);
  }, onError);
};

export const saveWebApp = async (data, id = null) => {
  const payload = { ...data, updatedAt: serverTimestamp() };
  if (id) {
    // Besitzangaben werden nicht mitgeschickt: Die Regeln verlangen, dass sie
    // unverändert bleiben.
    return updateDoc(doc(db, 'webApps', id), payload);
  }
  return addDoc(collection(db, 'webApps'), {
    ...payload,
    iconHash: '',
    iconSourceUrl: '',
    iconUpdatedAt: null,
    ownerUid: auth.currentUser?.uid || '',
    ownerEmail: auth.currentUser?.email || '',
    createdAt: serverTimestamp(),
  });
};

export const deleteWebApp = async (id) => {
  if (!id) throw new Error('Eintrag ohne ID kann nicht gelöscht werden.');
  return deleteDoc(doc(db, 'webApps', id));
};

/** Holt das Icon serverseitig; im Browser scheitert das an CORS. */
export const refreshWebAppIcons = async (webAppId = null) => {
  const refresh = httpsCallable(functions, 'refreshWebAppIcons');
  const response = await refresh(webAppId ? { webAppId } : {});
  return response.data?.results || [];
};

// Einladungen
//
// Sämtliche Zugriffe laufen über Cloud Functions. Die Collection `invitations`
// hat bewusst keine Client-Regel: Sie enthält den Hash des Einladungstokens und
// darf vom Browser aus weder gelesen noch geschrieben werden.

/** Legt eine Einladung an. Nur Admins; die Function prüft die Rolle erneut. */
export const createUserInvitation = async ({ email, displayName, expiresInDays }) => {
  const create = httpsCallable(functions, 'createUserInvitation', { timeout: 150000 });
  const response = await create({ email, displayName, expiresInDays });
  return response.data;
};

export const listUserInvitations = async () => {
  const list = httpsCallable(functions, 'listUserInvitations');
  const response = await list({});
  return response.data?.invitations || [];
};

/** action: 'renew' | 'revoke' | 'delete' */
export const manageUserInvitation = async (invitationId, action, expiresInDays) => {
  const manage = httpsCallable(functions, 'manageUserInvitation', { timeout: 150000 });
  const response = await manage({ invitationId, action, expiresInDays });
  return response.data;
};

/** Prüft einen Einladungslink, ohne Anmeldung. */
export const inspectUserInvitation = async (invitationId, token) => {
  const inspect = httpsCallable(functions, 'inspectUserInvitation');
  const response = await inspect({ invitationId, token });
  return response.data;
};

/** Löst die Einladung ein und legt das Konto an. */
export const acceptUserInvitation = async (invitationId, token, password) => {
  const accept = httpsCallable(functions, 'acceptUserInvitation');
  const response = await accept({ invitationId, token, password });
  return response.data;
};
