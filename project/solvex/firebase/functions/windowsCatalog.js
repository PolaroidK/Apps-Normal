const crypto = require("node:crypto");
const { HttpsError } = require("firebase-functions/v2/https");
const { FieldValue } = require("firebase-admin/firestore");
const { releaseFileKey, assertFilesNotDeleting, queueReplacedFiles, flushCleanup } = require("./catalogReleases");

const CATEGORIES = ["System", "Sicherheit", "Alltag & Zuhause", "Finanzen", "Produktivität", "Lernen & Wissen", "Beruf & Praxis", "Medien", "Kommunikation", "Gesundheit", "Smart Home", "Entwicklung", "News & Wetter", "Shopping", "Spiele"];
const validId = (value) => typeof value === "string" && /^[\w-]{1,128}$/.test(value);

/** Alte Download-Adressen nur aus dem eigenen Bucket und Windows-Ordner übernehmen. */
const archivePathOf = (entry, bucketName) => {
  if (entry.archivePath) return entry.archivePath;
  if (!entry.archiveUrl) return "";
  try {
    const url = new URL(entry.archiveUrl);
    const match = /^\/v0\/b\/([^/]+)\/o\/([^/]+)$/.exec(url.pathname);
    if (match && decodeURIComponent(match[1]) === bucketName) return decodeURIComponent(match[2]);
  } catch { /* Ungültige Altadresse bleibt gesperrt. */ }
  throw new HttpsError("failed-precondition", "Die bisherige Datei liegt nicht im vorgesehenen Bucket.");
};

const validPath = (value) => typeof value === "string" && /^windows\/[A-Za-z0-9._-]+\.(zip|exe)$/i.test(value);

/** Datei- und Katalogfreigabe werden ausschließlich serverseitig geändert. */
const createWindowsCatalog = ({ db, bucket }) => {
  const requireAdmin = async (request) => {
    if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Bitte anmelden.");
    const user = await db.collection("users").doc(request.auth.uid).get();
    if (user.data()?.role !== "admin") throw new HttpsError("permission-denied", "Nur Administratoren dürfen Windows-Anwendungen verwalten.");
  };

  const acquire = async (entryRef, token, mustExist) => db.runTransaction(async (tx) => {
    const snapshot = await tx.get(entryRef);
    if (mustExist && !snapshot.exists) throw new HttpsError("not-found", "Der Windows-Eintrag wurde entfernt.");
    const previous = snapshot.data() || null;
    // Abgebrochene Läufe bleiben sichtbar gesperrt statt nach Zeitablauf einen
    // möglicherweise noch laufenden Dateivorgang parallel zu überholen.
    if (previous?._catalogMutation) throw new HttpsError("aborted", "Dieser Eintrag wird gerade bearbeitet. Bei einer verbliebenen Sperre bitte die Administration verständigen.");
    tx.set(entryRef, { _catalogMutation: token }, { merge: true });
    return previous;
  });

  const release = async (entryRef, token, previous) => db.runTransaction(async (tx) => {
    const current = await tx.get(entryRef);
    if (current.data()?._catalogMutation !== token) return;
    if (previous) tx.update(entryRef, { _catalogMutation: FieldValue.delete() });
    else tx.delete(entryRef);
  });

  const removeFileClaim = path => db.collection("windowsFiles").doc(crypto.createHash("sha256").update(path).digest("hex")).delete();

  const setAccess = async (file, metadata, areaId, ready, entryId) => {
    const custom = { ...(metadata.metadata || {}), windowsAreaId: areaId,
      windowsCatalogReady: ready ? "true" : "false", windowsEntryId: entryId };
    delete custom.firebaseStorageDownloadTokens;
    // Serverseitige Neuschreibung derselben Datei ersetzt die Metadaten vollständig
    // und entzieht damit auch bereits ausgegebene Firebase-Download-Tokens.
    // Ein bloßes Patchen einzelner Metadaten bewahrt solche Tokens im Emulator.
    await file.copy(file, {
      contentType: metadata.contentType || "application/octet-stream",
      contentDisposition: metadata.contentDisposition || "attachment",
      cacheControl: "private, no-store, max-age=0",
      metadata: custom,
    });
  };

  const save = async (request) => {
    await requireAdmin(request);
    const input = request.data || {};
    if (input.id != null && !validId(input.id)) throw new HttpsError("invalid-argument", "Ungültige Eintragskennung.");
    const name = String(input.name || "").trim();
    const version = String(input.version || "").trim();
    const description = String(input.description || "").trim();
    if (!name || name.length > 160 || !version || version.length > 80 || description.length > 4000
      || !CATEGORIES.includes(input.category) || !validId(input.areaId)) {
      throw new HttpsError("invalid-argument", "Name, Version, Kategorie und ein gültiger Windows-Bereich sind erforderlich.");
    }
    const area = await db.collection("windowsAreas").doc(input.areaId).get();
    if (!area.exists) throw new HttpsError("failed-precondition", "Der Windows-Bereich existiert nicht mehr.");
    if (!input.id && !validPath(input.archivePath)) throw new HttpsError("invalid-argument", "Eine Windows-Datei fehlt.");
    // Wiederholung nach einer unterbrochenen Antwort legt keinen zweiten Eintrag an.
    let matchedId = input.id;
    if (!matchedId) {
      const [uploaded] = await bucket.file(input.archivePath).getMetadata();
      const key = releaseFileKey(uploaded.metadata?.originalName || input.archivePath.split("/").pop());
      const existing = await db.collection("windowsApps").get();
      const matches = existing.docs.filter(doc => releaseFileKey(doc.data().fileName || doc.data().archivePath?.split("/").pop()) === key);
      if (matches.length > 1) throw new HttpsError("failed-precondition", "Mehrere Windows-Einträge passen zu diesem Dateinamen. Bitte zuerst bereinigen.");
      matchedId = matches[0]?.id || crypto.createHash("sha256").update(key).digest("hex").slice(0, 32);
    }
    const entryRef = db.collection("windowsApps").doc(matchedId);
    const token = crypto.randomUUID();
    const previous = await acquire(entryRef, token, Boolean(input.id));
    let file;
    let metadata;
    let oldFile;
    let oldMetadata;
    let touchedFile = false;
    let touchedOld = false;
    let committed = false;
    try {
      const oldPath = previous ? archivePathOf(previous, bucket.name) : "";
      const path = input.archivePath || oldPath;
      if (!validPath(path)) throw new HttpsError("invalid-argument", "Bitte eine ZIP- oder EXE-Datei im Windows-Ordner auswählen.");
      file = bucket.file(path);
      [metadata] = await file.getMetadata();
      if (Number(metadata.size) <= 0) throw new HttpsError("invalid-argument", "Die Datei ist leer.");
      const owner = metadata.metadata?.ownerUid;
      const assignedEntry = metadata.metadata?.windowsEntryId;
      if ((assignedEntry && assignedEntry !== entryRef.id)
        || (path !== oldPath && owner !== request.auth.uid)) {
        throw new HttpsError("permission-denied", "Diese Datei gehört nicht zu diesem Upload.");
      }
      // Auch zwei gleichzeitig begonnene Einträge dürfen dieselbe Datei nicht
      // verschiedenen Bereichen zuweisen.
      const claimRef = db.collection("windowsFiles").doc(crypto.createHash("sha256").update(path).digest("hex"));
      await db.runTransaction(async tx => {
        const claim = await tx.get(claimRef);
        if (claim.exists && claim.data().entryId !== entryRef.id) throw new HttpsError("failed-precondition", "Die Datei ist bereits einem anderen Eintrag zugeordnet.");
        tx.set(claimRef, { entryId: entryRef.id, archivePath: path });
      });
      if (oldPath && oldPath !== path) {
        if (!validPath(oldPath)) throw new HttpsError("failed-precondition", "Der bisherige Dateipfad ist ungültig.");
        oldFile = bucket.file(oldPath);
        [oldMetadata] = await oldFile.getMetadata();
        touchedOld = true;
        await setAccess(oldFile, oldMetadata, previous.areaId || "", false, entryRef.id);
      }
      touchedFile = true;
      await setAccess(file, metadata, input.areaId, true, entryRef.id);
      await db.runTransaction(async (tx) => {
        const current = await tx.get(entryRef);
        const currentArea = await tx.get(area.ref);
        if (current.data()?._catalogMutation !== token || !currentArea.exists) throw new HttpsError("aborted", "Eintrag oder Bereich wurde zwischenzeitlich geändert.");
        await assertFilesNotDeleting(tx, db, bucket.name, { archivePath: path });
        queueReplacedFiles(tx, db, bucket.name, previous || {}, { archivePath: path });
        tx.set(entryRef, {
          fileKey: releaseFileKey(metadata.metadata?.originalName || path.split("/").pop()),
          name, version, description, category: input.category,
          areaId: input.areaId, areaName: currentArea.data().name || "",
          archivePath: path, fileName: String(metadata.metadata?.originalName || previous?.fileName || path.split("/").pop()),
          sizeBytes: Number(metadata.size), catalogReady: true,
          ownerUid: previous?.ownerUid || request.auth.uid,
          ownerEmail: previous?.ownerEmail || request.auth.token?.email || "",
          createdAt: previous?.createdAt || FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
        });
      });
      committed = true;
      let { cleanupPending } = await flushCleanup(db, bucket, oldFile ? [oldFile.name] : []);
      if (oldFile && !cleanupPending) await removeFileClaim(oldFile.name).catch(() => { cleanupPending = true; });
      return { id: entryRef.id, cleanupPending };
    } catch (error) {
      if (!committed) {
        // Die Dateien bleiben erhalten. Entzugene URL-Tokens werden bewusst
        // nicht wiederhergestellt; der angemeldete SDK-Abruf bleibt nutzbar.
        if (touchedFile) await setAccess(file, metadata, metadata.metadata?.windowsAreaId || "", metadata.metadata?.windowsCatalogReady === "true", metadata.metadata?.windowsEntryId || "");
        if (touchedOld) await setAccess(oldFile, oldMetadata, oldMetadata.metadata?.windowsAreaId || "", oldMetadata.metadata?.windowsCatalogReady === "true", entryRef.id);
        await release(entryRef, token, previous);
      }
      throw error;
    }
  };

  const remove = async (request) => {
    await requireAdmin(request);
    if (!validId(request.data?.id)) throw new HttpsError("invalid-argument", "Eintragskennung fehlt.");
    const entryRef = db.collection("windowsApps").doc(request.data.id);
    const token = crypto.randomUUID();
    const previous = await acquire(entryRef, token, true);
    let file;
    let metadata;
    try {
      const path = archivePathOf(previous, bucket.name);
      if (!validPath(path)) throw new HttpsError("failed-precondition", "Der bisherige Dateipfad ist ungültig.");
      file = bucket.file(path);
      if ((await file.exists())[0]) {
        [metadata] = await file.getMetadata();
        await setAccess(file, metadata, previous.areaId || "", false, entryRef.id);
      }
      await db.runTransaction(async (tx) => {
        const current = await tx.get(entryRef);
        if (current.data()?._catalogMutation !== token) throw new HttpsError("aborted", "Der Eintrag wurde zwischenzeitlich geändert.");
        queueReplacedFiles(tx, db, bucket.name, previous, {});
        tx.delete(entryRef);
      });
    } catch (error) {
      if (file && metadata) await setAccess(file, metadata, previous.areaId || "", metadata.metadata?.windowsCatalogReady === "true", entryRef.id);
      await release(entryRef, token, previous);
      throw error;
    }
    let { cleanupPending } = await flushCleanup(db, bucket, [file.name]);
    if (!cleanupPending) await removeFileClaim(file.name).catch(() => { cleanupPending = true; });
    return { cleanupPending };
  };
  const removeArea = async request => {
    await requireAdmin(request);
    if (!validId(request.data?.id)) throw new HttpsError("invalid-argument", "Bereichskennung fehlt.");
    await db.runTransaction(async tx => {
      const area = db.collection("windowsAreas").doc(request.data.id);
      const entries = await tx.get(db.collection("windowsApps").where("areaId", "==", request.data.id).limit(1));
      if (!entries.empty) throw new HttpsError("failed-precondition", "Diesem Bereich sind noch Windows-Anwendungen zugeordnet.");
      tx.delete(area);
    });
    return { deleted: true };
  };
  return { save, remove, removeArea };
};

module.exports = { createWindowsCatalog, CATEGORIES };
