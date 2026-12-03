const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { getStorage } = require("firebase-admin/storage");
const { onDocumentCreated, onDocumentUpdated, onDocumentWritten } = require("firebase-functions/v2/firestore");
const { HttpsError, onCall } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { defineSecret } = require("firebase-functions/params");
const { sendInvitationMail } = require("./invitationMail");
const smtpPassword = defineSecret("SOLVEX_SMTP_PASSWORD");
const crypto = require("crypto");
const webAppIcon = require("./webAppIcon");
const { NEW_APP_TOPIC, updateTopicFor } = require("./notificationTopics");
const { createWindowsCatalog } = require("./windowsCatalog");
const { saveCatalogApp, queueReplacedFiles, flushCleanup } = require("./catalogReleases");

initializeApp();

const SERVICE_ACCOUNT = "solvex-ba8d1@appspot.gserviceaccount.com";
const FUNCTIONS_REGION = "europe-west1";
const APP_DOCUMENT = "apps/{appId}";
const RATING_DOCUMENT = "apps/{appId}/ratings/{userId}";
const USER_DOCUMENT = "users/{uid}";
const INVITATION_COLLECTION = "invitations";
const SOLVEX_PACKAGE_NAME = "de.solvex.store";
const INVITATION_BASE_URL = "https://solvex-store.web.app/einladung";

const asNumber = (value) => {
  const number = Number(value);
  return Number.isFinite(number) ? number : 0;
};

const appTitle = (app) => app?.appName || app?.name || "Eine App";

/**
 * Hosts, die geprüft oder deren Icons geholt werden dürfen.
 *
 * Zuvor eine feste Liste im Code. Seit das Verzeichnis in Firestore gepflegt
 * wird, kommt sie von dort: Andernfalls schlüge die Statusprüfung für jede neu
 * angelegte Web-App fehl, und die Liste müsste bei jeder Änderung mitgepflegt
 * werden.
 *
 * Die Beschränkung selbst bleibt wichtig. Sie verhindert, dass diese Funktionen
 * zu einem Werkzeug werden, mit dem sich beliebige Adressen aus der
 * Google-Infrastruktur heraus abrufen lassen.
 */
const registeredWebAppHosts = async () => {
  const snapshot = await getFirestore().collection("webApps").get();
  const hosts = new Set();
  for (const entry of snapshot.docs) {
    const url = entry.data()?.url;
    if (!url) continue;
    try {
      hosts.add(new URL(url).hostname);
    } catch {
      // Unbrauchbare URL im Datensatz wird übergangen.
    }
  }
  return hosts;
};

/** Blockt Ziele, die nicht öffentlich erreichbar sein sollen. */
const isPubliclyRoutable = (hostname) => {
  const lower = hostname.toLowerCase();
  if (lower === "localhost" || lower.endsWith(".localhost") || lower.endsWith(".internal")) return false;
  if (/^(10\.|127\.|0\.|169\.254\.|192\.168\.)/.test(lower)) return false;
  if (/^172\.(1[6-9]|2\d|3[01])\./.test(lower)) return false;
  if (lower.startsWith("[") || lower.includes(":")) return false;
  return true;
};

const getUserRole = async (uid) => {
  if (!uid) return null;
  const snapshot = await getFirestore().collection("users").doc(uid).get();
  return snapshot.exists ? snapshot.data()?.role || null : null;
};

const normalizeEmail = (value) => String(value || "").trim().toLowerCase();

const isValidEmail = (email) => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);

const hashInvitationToken = (token) => crypto
  .createHash("sha256")
  .update(String(token || ""), "utf8")
  .digest("hex");

const tokenMatches = (token, expectedHash) => {
  const actual = Buffer.from(hashInvitationToken(token), "hex");
  const expected = Buffer.from(String(expectedHash || ""), "hex");
  return actual.length === expected.length && crypto.timingSafeEqual(actual, expected);
};

const readValidInvitation = async (invitationId, token) => {
  const safeId = String(invitationId || "").trim();
  const safeToken = String(token || "").trim();
  if (!safeId || !safeToken) {
    throw new HttpsError("invalid-argument", "Der Einladungslink ist unvollständig.");
  }

  const ref = getFirestore().collection(INVITATION_COLLECTION).doc(safeId);
  const snapshot = await ref.get();
  const invitation = snapshot.exists ? snapshot.data() : null;

  if (!invitation || !tokenMatches(safeToken, invitation.tokenHash)) {
    throw new HttpsError("not-found", "Diese Einladung ist ungültig.");
  }
  if (invitation.status !== "pending") {
    throw new HttpsError("failed-precondition", "Diese Einladung wurde bereits verwendet oder widerrufen.");
  }
  if (!invitation.expiresAt || invitation.expiresAt.toMillis() <= Date.now()) {
    throw new HttpsError("deadline-exceeded", "Diese Einladung ist abgelaufen.");
  }

  return { ref, invitation };
};

const getSolvexRelease = async () => {
  const snapshot = await getFirestore()
    .collection("apps")
    .where("packageName", "==", SOLVEX_PACKAGE_NAME)
    .limit(1)
    .get();
  const releaseDoc = snapshot.docs[0];
  const release = releaseDoc?.data();
  if (!releaseDoc || !release?.apkUrl) {
    throw new HttpsError("failed-precondition", "Die aktuelle Solvex-APK ist nicht verfügbar.");
  }
  return {
    appId: releaseDoc.id,
    appName: appTitle(release),
    version: String(release.version || ""),
    versionCode: asNumber(release.versionCode),
    apkUrl: release.apkUrl,
    apkFileName: String(release.apkFileName || "Solvex.apk"),
  };
};

const hasNewRelease = (before, after) => {
  if (!before || !after) return false;

  const beforeCode = asNumber(before.versionCode);
  const afterCode = asNumber(after.versionCode);
  if (afterCode > beforeCode) return true;

  return Boolean(
    after.apkUrl &&
      after.apkUrl !== before.apkUrl &&
      (after.version !== before.version || afterCode >= beforeCode)
  );
};

/**
 * Apps in einem Bereich mit eingeschränktem Zugang lösen bewusst keine
 * Benachrichtigung aus.
 *
 * Paketgenaue Update-Topics lösen dieses Problem nicht: FCM lässt jedes Gerät
 * jedes Topic abonnieren, also wären Name und Paketkennung trotzdem keine
 * Zugangsgrenze. Gezielt an die Geräte der Mitglieder zu senden setzte einen
 * Tokenspeicher je Konto voraus, den es hier nicht gibt. Mitglieder sehen die
 * App im Store, bekommen dafür aber keine Push-Meldung.
 */
const isRestrictedApp = (app) => typeof app?.areaId === "string" && app.areaId !== "";

const sendTopicNotification = async ({ type, title, body, appId, app }) => {
  const packageName = app?.packageName || "";
  const version = app?.version || "";
  const versionCode = String(app?.versionCode || "");
  const topic = type === "app_update" ? updateTopicFor(packageName) : NEW_APP_TOPIC;

  // Ohne Paketname kann kein Gerät gezielt einem Update zugeordnet werden.
  // Der Store-Eintrag bleibt sichtbar; nur eine fachlich falsche Push-Meldung
  // an alle Geräte wird vermieden.
  if (!topic) return null;

  await getMessaging().send({
    topic,
    notification: { title, body },
    data: {
      type,
      appId,
      packageName,
      version,
      versionCode,
      navigate_to: type === "app_update" ? "updates" : "store",
    },
    android: {
      priority: "high",
      notification: {
        channelId: "solvex_updates_channel",
        // Kein clickAction: Der Wert setzt die Intent-Action des Taps. Es gibt
        // keine Activity mit passendem Intent-Filter, der Tap lief deshalb ins
        // Leere und die Benachrichtigung verschwand nur. Ohne clickAction
        // startet FCM die Launcher-Activity und liefert data als Extras mit.
      },
    },
  });
};

exports.notifyNewApp = onDocumentCreated(
  {
    document: APP_DOCUMENT,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (event) => {
    const app = event.data?.data();
    if (!app) return null;
    if (isRestrictedApp(app)) return null;

    const name = appTitle(app);

    return sendTopicNotification({
      type: "new_app",
      title: "Neue App verfügbar",
      body: `${name} wurde im privaten Appstore veröffentlicht.`,
      appId: event.params.appId,
      app,
    });
  }
);

exports.notifyAppUpdate = onDocumentUpdated(
  {
    document: APP_DOCUMENT,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();

    if (!hasNewRelease(before, after)) {
      return null;
    }
    if (isRestrictedApp(after)) return null;

    const name = appTitle(after);
    const version = after?.version ? ` ${after.version}` : "";

    return sendTopicNotification({
      type: "app_update",
      title: "Update verfügbar",
      body: `${name}${version} ist jetzt verfügbar.`,
      appId: event.params.appId,
      app: after,
    });
  }
);

exports.updateAppRatingSummary = onDocumentWritten(
  {
    document: RATING_DOCUMENT,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (event) => {
    const { appId } = event.params;
    const ratingsSnapshot = await getFirestore()
      .collection("apps")
      .doc(appId)
      .collection("ratings")
      .get();

    let ratingCount = 0;
    let ratingSum = 0;

    ratingsSnapshot.forEach((doc) => {
      const rating = Number(doc.data()?.rating);
      if (Number.isInteger(rating) && rating >= 1 && rating <= 5) {
        ratingCount += 1;
        ratingSum += rating;
      }
    });

    const averageRating = ratingCount > 0 ? ratingSum / ratingCount : 0;

    return getFirestore()
      .collection("apps")
      .doc(appId)
      .set(
        {
          averageRating,
          ratingCount,
          ratingUpdatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
  }
);

exports.deleteUserAccount = onCall(
  {
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (request) => {
    const callerUid = request.auth?.uid;
    const targetUid = String(request.data?.userId || "").trim();

    if (!callerUid) {
      throw new HttpsError("unauthenticated", "Du bist nicht angemeldet.");
    }
    if (!targetUid) {
      throw new HttpsError("invalid-argument", "Benutzer-ID fehlt.");
    }
    if (callerUid === targetUid) {
      throw new HttpsError("failed-precondition", "Du kannst dein eigenes Konto nicht löschen.");
    }

    const callerRole = await getUserRole(callerUid);
    if (callerRole !== "admin") {
      throw new HttpsError("permission-denied", "Nur Admins dürfen Benutzer löschen.");
    }

    const userRef = getFirestore().collection("users").doc(targetUid);
    const targetSnapshot = await userRef.get();
    const targetRole = targetSnapshot.exists ? targetSnapshot.data()?.role || "user" : null;

    if (targetRole !== "user") {
      throw new HttpsError("failed-precondition", "Admins können hier nicht gelöscht werden.");
    }

    try {
      await getAuth().deleteUser(targetUid);
    } catch (error) {
      if (error?.code !== "auth/user-not-found") {
        throw error;
      }
    }

    // Interne Namenszuweisung zusammen mit dem Profil entfernen.
    const removal = getFirestore().batch();
    removal.delete(userRef);
    removal.delete(getFirestore().collection("adminUserLabels").doc(targetUid));
    await removal.commit();
    return { success: true };
  }
);

exports.checkWebAppStatuses = onCall(
  {
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
    timeoutSeconds: 30,
  },
  async (request) => {
    const callerUid = request.auth?.uid;
    const urls = Array.isArray(request.data?.urls) ? request.data.urls : [];

    if (!callerUid) {
      throw new HttpsError("unauthenticated", "Du bist nicht angemeldet.");
    }

    const callerRole = await getUserRole(callerUid);
    if (callerRole !== "admin") {
      throw new HttpsError("permission-denied", "Nur Admins dürfen den Web-App-Status prüfen.");
    }

    const safeUrls = urls
      .map((url) => String(url || "").trim())
      .filter(Boolean)
      .slice(0, 10);

    const allowedHosts = await registeredWebAppHosts();

    const results = await Promise.all(
      safeUrls.map(async (url) => {
        const startedAt = Date.now();
        try {
          const parsedUrl = new URL(url);
          if (parsedUrl.protocol !== "https:"
            || !allowedHosts.has(parsedUrl.hostname)
            || !isPubliclyRoutable(parsedUrl.hostname)) {
            throw new HttpsError("invalid-argument", "Diese URL darf nicht geprüft werden.");
          }

          const controller = new AbortController();
          const timeout = setTimeout(() => controller.abort(), 8000);
          const response = await fetch(parsedUrl.toString(), {
            method: "GET",
            redirect: "follow",
            signal: controller.signal,
            headers: {
              "User-Agent": "Solvex-Status-Check/1.0",
            },
          });
          clearTimeout(timeout);

          const latencyMs = Date.now() - startedAt;
          return {
            url,
            online: response.status >= 200 && response.status < 400,
            statusCode: response.status,
            latencyMs,
            checkedAt: new Date().toISOString(),
          };
        } catch (error) {
          return {
            url,
            online: false,
            statusCode: null,
            latencyMs: Date.now() - startedAt,
            checkedAt: new Date().toISOString(),
            error: error?.name === "AbortError" ? "Timeout" : "Nicht erreichbar",
          };
        }
      })
    );

    return { results };
  }
);

/**
 * Spiegelt die Rolle aus `users/{uid}` in einen Custom Claim des Auth-Kontos.
 *
 * Firebase Storage Rules können `firestore.get()` nur eingeschränkt und nicht
 * zuverlässig auswerten. Ohne eine belastbare Quelle waren dort zwei Admin-UIDs
 * fest verdrahtet – mit der Folge, dass ein Rollenentzug in Firestore die
 * Schreibrechte auf Storage nicht beendet hätte.
 *
 * Der Claim steht dagegen im ID-Token und ist in Firestore- wie Storage-Rules
 * gleichermaßen prüfbar. Die Rolle in Firestore bleibt die führende Quelle;
 * dieser Trigger hält den Claim automatisch nach.
 *
 * Ein Client übernimmt einen geänderten Claim erst mit einem frischen ID-Token.
 * Das geschieht spätestens nach einer Stunde, sofort bei erneuter Anmeldung oder
 * über `getIdToken(true)`.
 */
exports.syncAdminClaim = onDocumentWritten(
  {
    document: USER_DOCUMENT,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (event) => {
    const uid = event.params.uid;
    const role = event.data?.after?.exists ? event.data.after.data()?.role : null;
    const shouldBeAdmin = role === "admin";

    let user;
    try {
      user = await getAuth().getUser(uid);
    } catch (error) {
      // Ein fehlendes Auth-Konto ist ein zulässiger Zustand, alles andere nicht.
      // Ein verschluckter Berechtigungsfehler würde den Claim stillschweigend
      // nicht setzen und damit Rechte falsch stehen lassen.
      if (error?.code === "auth/user-not-found") return null;
      throw error;
    }

    const isAdmin = user.customClaims?.admin === true;
    if (isAdmin === shouldBeAdmin) return null;

    const claims = { ...(user.customClaims || {}) };
    if (shouldBeAdmin) {
      claims.admin = true;
    } else {
      delete claims.admin;
    }

    await getAuth().setCustomUserClaims(uid, claims);
    return null;
  }
);


// ---------------------------------------------------------------------------
// Bereiche mit eingeschränktem Zugang
// ---------------------------------------------------------------------------

/**
 * Ein App-Eintrag trägt in `areaId` entweder den leeren Text – dann sehen ihn
 * alle – oder die Kennung eines Bereichs. Wer einen Bereich sehen darf, steht
 * als Liste von E-Mail-Adressen im Bereichsdokument; die Adresse ist die
 * bedienbare Größe, denn ein Admin kennt sie, die UID nicht.
 *
 * Daraus abgeleitet werden zwei Dinge:
 *
 * - `users/{uid}.areas` für die Firestore-Regeln. Der Wert steht sofort.
 * - der Custom Claim `areas` für die Storage-Regeln. Dort ist ein
 *   `firestore.get()` nicht verlässlich, deshalb derselbe Weg wie beim
 *   Admin-Recht. Ein Client übernimmt einen geänderten Claim erst mit einem
 *   frischen ID-Token, spätestens nach einer Stunde.
 *
 * Beide Trigger laufen in dieselbe Funktion `applyAreasForUser`. Sie schreibt
 * nur bei tatsächlicher Abweichung; dadurch löst der eigene Schreibvorgang zwar
 * einen weiteren Lauf aus, der aber nichts mehr zu tun findet und endet.
 */

const AREA_COLLECTION = "appAreas";
const AREA_DOCUMENT = "appAreas/{areaId}";

const sameStringList = (first, second) => {
  if (first.length !== second.length) return false;
  return first.every((value, index) => value === second[index]);
};

/** Alle Bereiche, für die diese Adresse hinterlegt ist – sortiert und ohne Dubletten. */
const areasForEmail = async (email, collectionName = AREA_COLLECTION) => {
  const normalized = normalizeEmail(email);
  if (!normalized) return [];
  const snapshot = await getFirestore()
    .collection(collectionName)
    .where("memberEmails", "array-contains", normalized)
    .get();
  return [...new Set(snapshot.docs.map((doc) => doc.id))].sort();
};

/**
 * Gleicht Nutzerdokument und Custom Claim eines Kontos mit den Bereichen ab.
 * Ein fehlendes Auth-Konto ist ein zulässiger Zustand: Die Adresse kann in einem
 * Bereich stehen, bevor sich jemand registriert hat. Sobald das Konto entsteht,
 * greift der Abgleich über den Trigger auf `users/{uid}`.
 */
const applyAreasForUser = async (uid, email) => {
  if (!uid) return null;
  const [areas, windowsAreas] = await Promise.all([areasForEmail(email), areasForEmail(email, "windowsAreas")]);

  const userRef = getFirestore().collection("users").doc(uid);
  const snapshot = await userRef.get();
  if (snapshot.exists) {
    const current = Array.isArray(snapshot.data()?.areas) ? snapshot.data().areas : [];
    const currentWindows = Array.isArray(snapshot.data()?.windowsAreas) ? snapshot.data().windowsAreas : [];
    if (!sameStringList(current, areas) || !sameStringList(currentWindows, windowsAreas)) {
      await userRef.update({ areas, windowsAreas });
    }
  }

  let user;
  try {
    user = await getAuth().getUser(uid);
  } catch (error) {
    if (error?.code === "auth/user-not-found") return null;
    throw error;
  }

  const currentClaim = Array.isArray(user.customClaims?.areas) ? user.customClaims.areas : [];
  const currentWindowsClaim = Array.isArray(user.customClaims?.windowsAreas) ? user.customClaims.windowsAreas : [];
  if (sameStringList(currentClaim, areas) && sameStringList(currentWindowsClaim, windowsAreas)) return null;

  const claims = { ...(user.customClaims || {}) };
  if (areas.length > 0) {
    claims.areas = areas;
  } else {
    delete claims.areas;
  }
  if (windowsAreas.length > 0) claims.windowsAreas = windowsAreas;
  else delete claims.windowsAreas;
  await getAuth().setCustomUserClaims(uid, claims);
  return null;
};

/**
 * Hält die Freischaltung eines einzelnen Kontos nach. Deckt den Fall ab, dass
 * die Adresse schon in einem Bereich stand, bevor das Konto existierte.
 */
exports.syncUserAreas = onDocumentWritten(
  {
    document: USER_DOCUMENT,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (event) => {
    const after = event.data?.after;
    if (!after?.exists) return null;
    return applyAreasForUser(event.params.uid, after.data()?.email);
  }
);

/**
 * Hält die Freischaltung aller Konten nach, deren Adresse in diesem Bereich
 * hinzugekommen oder weggefallen ist. Beide Seiten werden betrachtet: Wer
 * entfernt wurde, verliert den Zugang nur, wenn auch sein Nutzerdokument
 * nachgezogen wird.
 */
exports.syncAppAreaMembers = onDocumentWritten(
  {
    document: AREA_DOCUMENT,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (event) => {
    const emailsOf = (snapshot) => {
      if (!snapshot?.exists) return [];
      const value = snapshot.data()?.memberEmails;
      return Array.isArray(value) ? value.map(normalizeEmail).filter(Boolean) : [];
    };

    const affected = new Set([
      ...emailsOf(event.data?.before),
      ...emailsOf(event.data?.after),
    ]);

    const db = getFirestore();

    // Der Name liegt zusätzlich an jedem App-Eintrag, weil ein Mitglied das
    // Bereichsdokument nicht lesen darf – dort stehen die Adressen der anderen.
    // Eine Umbenennung muss deshalb durchgereicht werden.
    const nameBefore = event.data?.before?.exists ? event.data.before.data()?.name : null;
    const nameAfter = event.data?.after?.exists ? event.data.after.data()?.name : null;
    if (nameAfter && nameAfter !== nameBefore) {
      const apps = await db.collection("apps").where("areaId", "==", event.params.areaId).get();
      for (const app of apps.docs) {
        if (app.data()?.areaName !== nameAfter) {
          await app.ref.update({ areaName: nameAfter });
        }
      }
    }

    for (const email of affected) {
      // Die Adresse muss nicht zu einem Konto gehören; dann gibt es nichts zu tun.
      const users = await db.collection("users").where("email", "==", email).get();
      for (const user of users.docs) {
        await applyAreasForUser(user.id, email);
      }
    }
    return null;
  }
);


// Windows-Bereiche besitzen eigene Mitgliedschaften; Android-Bereiche bleiben getrennt.
exports.syncWindowsAreaMembers = onDocumentWritten(
  { document: "windowsAreas/{areaId}", region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT },
  async (event) => {
    const before = event.data?.before?.exists ? event.data.before.data() : {};
    const after = event.data?.after?.exists ? event.data.after.data() : {};
    const db = getFirestore();
    if (after.name && before.name !== after.name) {
      const entries = await db.collection("windowsApps").where("areaId", "==", event.params.areaId).get();
      for (const entry of entries.docs) await entry.ref.update({ areaName: after.name });
    }
    const emails = new Set([...(before.memberEmails || []), ...(after.memberEmails || [])].map(normalizeEmail).filter(Boolean));
    for (const email of emails) {
      const users = await db.collection("users").where("email", "==", email).get();
      for (const user of users.docs) await applyAreasForUser(user.id, email);
    }
    return null;
  }
);

exports.saveCatalogAppEntry = onCall(
  { region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT },
  request => saveCatalogApp({ db: getFirestore(), bucket: getStorage().bucket() }, request)
);

// Auch direkte spätere App-/Watch-Änderungen verlieren ihre Altdateien nicht
// beim Schließen eines Browsers. Die Warteschlange bleibt bei Fehlern erhalten.
exports.cleanupReplacedAppFiles = onDocumentUpdated(
  { document: APP_DOCUMENT, region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT, retry: true },
  async event => {
    const db = getFirestore();
    const bucket = getStorage().bucket();
    let paths = [];
    await db.runTransaction(async tx => {
      paths = queueReplacedFiles(tx, db, bucket.name, event.data.before.data(), event.data.after.data());
    });
    return flushCleanup(db, bucket, paths);
  }
);
exports.cleanupReplacedWindowsFiles = onDocumentUpdated(
  { document: "windowsApps/{appId}", region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT, retry: true },
  async event => {
    const db = getFirestore();
    const bucket = getStorage().bucket();
    let paths = [];
    await db.runTransaction(async tx => {
      paths = queueReplacedFiles(tx, db, bucket.name, event.data.before.data(), event.data.after.data());
    });
    return flushCleanup(db, bucket, paths);
  }
);
exports.retryCatalogFileCleanup = onSchedule(
  { schedule: "every 15 minutes", region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT },
  () => flushCleanup(getFirestore(), getStorage().bucket())
);

exports.saveWindowsAppEntry = onCall(
  { region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT },
  (request) => createWindowsCatalog({ db: getFirestore(), bucket: getStorage().bucket() }).save(request)
);
exports.deleteWindowsAreaEntry = onCall(
  { region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT },
  (request) => createWindowsCatalog({ db: getFirestore(), bucket: getStorage().bucket() }).removeArea(request)
);
exports.deleteWindowsAppEntry = onCall(
  { region: FUNCTIONS_REGION, serviceAccount: SERVICE_ACCOUNT },
  (request) => createWindowsCatalog({ db: getFirestore(), bucket: getStorage().bucket() }).remove(request)
);

const RESTRICTED_STORAGE_PREFIX = "restricted";
const PUBLIC_FOLDERS = { apk: "apks", icon: "icons", screenshot: "screenshots" };

/** Ordner, in den die Dateien eines Eintrags gehören. */
const folderForArea = (areaId, kind) => (
  areaId ? `${RESTRICTED_STORAGE_PREFIX}/${areaId}` : PUBLIC_FOLDERS[kind]
);

/**
 * Objektpfad aus einer Firebase-Download-Adresse.
 * Sie hat die Form https://…/o/<pfad-kodiert>?alt=media&token=…
 */
const storagePathFromUrl = (url) => {
  const match = /\/o\/([^?]+)/.exec(String(url || ""));
  if (!match) return "";
  try {
    return decodeURIComponent(match[1]);
  } catch {
    return "";
  }
};

const downloadUrlFor = (bucketName, path, token) => (
  `https://firebasestorage.googleapis.com/v0/b/${bucketName}` +
  `/o/${encodeURIComponent(path)}?alt=media&token=${token}`
);

/**
 * Verschiebt eine Datei in den Zielordner und gibt ihre neue Adresse zurück.
 *
 * Der Download-Token wird dabei bewusst neu vergeben: Eine Firebase-Adresse
 * trägt ihren Zugang im Token und wirkt unabhängig von den Storage-Regeln
 * weiter. Ohne neuen Token bliebe die alte, offen erreichbare Adresse einer App
 * gültig, die gerade in einen Bereich verschoben wurde.
 */
const moveStorageObject = async (bucket, url, targetFolder) => {
  const currentPath = storagePathFromUrl(url);
  if (!currentPath) return url;

  const fileName = currentPath.slice(currentPath.lastIndexOf("/") + 1);
  const targetPath = `${targetFolder}/${fileName}`;
  if (targetPath === currentPath) return url;

  const source = bucket.file(currentPath);
  const [exists] = await source.exists();
  if (!exists) return url;

  await source.move(targetPath);

  const moved = bucket.file(targetPath);
  const [metadata] = await moved.getMetadata();
  const token = crypto.randomUUID();
  await moved.setMetadata({
    metadata: { ...(metadata.metadata || {}), firebaseStorageDownloadTokens: token },
  });

  return downloadUrlFor(bucket.name, targetPath, token);
};

/**
 * Zieht Dateien und Bereichsnamen nach, wenn sich der Bereich eines Eintrags
 * ändert.
 *
 * Ohne diesen Lauf blieben die Dateien einer App, die nachträglich in einen
 * Bereich wandert, im offenen Ordner `apks`/`icons`/`screenshots` liegen, wo
 * jedes angemeldete Konto lesen darf.
 *
 * Der eigene Schreibvorgang löst einen weiteren Lauf aus; der findet dann keine
 * Bereichsänderung mehr und endet sofort.
 */
exports.moveAppFilesOnAreaChange = onDocumentUpdated(
  {
    document: APP_DOCUMENT,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after) return null;

    const previousArea = typeof before.areaId === "string" ? before.areaId : "";
    const currentArea = typeof after.areaId === "string" ? after.areaId : "";
    if (previousArea === currentArea) return null;

    const bucket = getStorage().bucket();
    const update = {};

    for (const [field, kind] of [["apkUrl", "apk"], ["wearApkUrl", "apk"], ["iconUrl", "icon"]]) {
      const url = after[field];
      if (!url) continue;
      const next = await moveStorageObject(bucket, url, folderForArea(currentArea, kind));
      if (next !== url) update[field] = next;
    }

    if (Array.isArray(after.screenshots) && after.screenshots.length > 0) {
      const folder = folderForArea(currentArea, "screenshot");
      const moved = [];
      let changed = false;
      for (const url of after.screenshots) {
        const next = await moveStorageObject(bucket, url, folder);
        if (next !== url) changed = true;
        moved.push(next);
      }
      if (changed) update.screenshots = moved;
    }

    if (Object.keys(update).length === 0) return null;
    await event.data.after.ref.update(update);
    return null;
  }
);

// ---------------------------------------------------------------------------
// Icons der Web-Anwendungen
// ---------------------------------------------------------------------------

const WEB_APP_ICON_FOLDER = "web-app-icons";
const FETCH_TIMEOUT_MS = 8000;
const MAX_ICON_BYTES = 2 * 1024 * 1024;

/** Holt eine Adresse mit Zeitgrenze und begrenzter Antwortgröße. */
const fetchWithLimit = async (url, { asText = false } = {}) => {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
  try {
    const response = await fetch(url, {
      redirect: "follow",
      signal: controller.signal,
      headers: { "User-Agent": "Solvex-Icon-Fetch/1.0" },
    });
    if (!response.ok) return null;

    const contentType = response.headers.get("content-type") || "";
    if (asText) {
      return { contentType, text: await response.text() };
    }

    const buffer = Buffer.from(await response.arrayBuffer());
    if (buffer.length === 0 || buffer.length > MAX_ICON_BYTES) return null;
    return { contentType, buffer };
  } catch {
    return null;
  } finally {
    clearTimeout(timeout);
  }
};

/**
 * Sucht das beste Icon einer Web-Anwendung und legt es ab, sofern es sich
 * geändert hat.
 *
 * Die Änderung wird über einen Inhaltshash erkannt. Ohne ihn würde jeder Lauf
 * eine neue Datei schreiben, obwohl sich nichts geändert hat.
 */
const refreshIconForWebApp = async (docSnapshot) => {
  const data = docSnapshot.data() || {};
  const pageUrl = data.url;
  const result = { id: docSnapshot.id, name: data.name || "", status: "unchanged" };

  if (!pageUrl) {
    return { ...result, status: "skipped", reason: "keine-url" };
  }

  let parsedPage;
  try {
    parsedPage = new URL(pageUrl);
  } catch {
    return { ...result, status: "skipped", reason: "ungueltige-url" };
  }
  if (parsedPage.protocol !== "https:" || !isPubliclyRoutable(parsedPage.hostname)) {
    return { ...result, status: "skipped", reason: "ziel-nicht-erlaubt" };
  }

  const page = await fetchWithLimit(parsedPage.toString(), { asText: true });

  let manifest = null;
  let manifestUrl = null;
  if (page?.text) {
    const manifestHref = webAppIcon.parseManifestHref(page.text);
    if (manifestHref) {
      manifestUrl = webAppIcon.toAbsoluteUrl(manifestHref, parsedPage.toString());
      if (manifestUrl) {
        const manifestResponse = await fetchWithLimit(manifestUrl, { asText: true });
        try {
          manifest = manifestResponse?.text ? JSON.parse(manifestResponse.text) : null;
        } catch {
          manifest = null;
        }
      }
    }
  }

  const candidates = webAppIcon.buildCandidateList({
    html: page?.text || "",
    manifest,
    pageUrl: parsedPage.toString(),
    manifestUrl,
  });

  for (const candidate of candidates) {
    const parsedCandidate = (() => {
      try { return new URL(candidate); } catch { return null; }
    })();
    if (!parsedCandidate || parsedCandidate.protocol !== "https:") continue;
    if (!isPubliclyRoutable(parsedCandidate.hostname)) continue;

    const icon = await fetchWithLimit(candidate);
    if (!icon?.buffer || !webAppIcon.isAllowedContentType(icon.contentType)) continue;

    const hash = webAppIcon.hashBuffer(icon.buffer);
    if (hash === data.iconHash) {
      return { ...result, status: "unchanged", iconSourceUrl: candidate };
    }

    const extension = webAppIcon.extensionForContentType(icon.contentType) || "png";
    const path = `${WEB_APP_ICON_FOLDER}/${docSnapshot.id}.${extension}`;
    const bucket = getStorage().bucket();
    const token = crypto.randomUUID();

    await bucket.file(path).save(icon.buffer, {
      contentType: icon.contentType.split(";")[0].trim(),
      metadata: {
        metadata: {
          firebaseStorageDownloadTokens: token,
          ownerUid: data.ownerUid || "",
          sourceUrl: candidate,
        },
      },
    });

    const iconUrl = `https://firebasestorage.googleapis.com/v0/b/${bucket.name}`
      + `/o/${encodeURIComponent(path)}?alt=media&token=${token}`;

    await docSnapshot.ref.update({
      iconUrl,
      iconHash: hash,
      iconSourceUrl: candidate,
      iconUpdatedAt: FieldValue.serverTimestamp(),
    });

    return { ...result, status: "updated", iconSourceUrl: candidate, iconUrl };
  }

  return { ...result, status: "kein-icon-gefunden" };
};

/** Manuelles Aktualisieren aus dem Dashboard heraus. */
exports.refreshWebAppIcons = onCall(
  {
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
    timeoutSeconds: 120,
  },
  async (request) => {
    const callerUid = request.auth?.uid;
    if (!callerUid) {
      throw new HttpsError("unauthenticated", "Du bist nicht angemeldet.");
    }
    if (await getUserRole(callerUid) !== "admin") {
      throw new HttpsError("permission-denied", "Nur Admins dürfen Icons aktualisieren.");
    }

    const requestedId = request.data?.webAppId;
    const collection = getFirestore().collection("webApps");
    const documents = requestedId
      ? [await collection.doc(String(requestedId)).get()].filter((entry) => entry.exists)
      : (await collection.get()).docs;

    const results = [];
    for (const entry of documents) {
      results.push(await refreshIconForWebApp(entry));
    }
    return { results };
  }
);

/**
 * Täglicher Abgleich aller Icons.
 *
 * Ohne ihn veralten die Icons still: Ändert eine Web-Anwendung ihr Symbol, zeigt
 * das Verzeichnis weiterhin das alte.
 */
exports.scheduledWebAppIconRefresh = onSchedule(
  {
    schedule: "0 4 * * *",
    timeZone: "Europe/Berlin",
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
    timeoutSeconds: 300,
  },
  async () => {
    const snapshot = await getFirestore().collection("webApps").get();
    for (const entry of snapshot.docs) {
      const outcome = await refreshIconForWebApp(entry);
      if (outcome.status === "updated") {
        console.log(`Icon aktualisiert: ${outcome.name} (${outcome.iconSourceUrl})`);
      }
    }
    return null;
  }
);

// ---------------------------------------------------------------------------
// Einladungen
//
// Wortgleich aus dem deployten Stand übernommen. Der Quellcode war nie
// eingecheckt und wurde aus dem Cloud-Functions-Quell-Bucket zurückgeholt.
// ---------------------------------------------------------------------------

// Ein Versandfehler darf den bereits erzeugten Link nicht verlieren lassen.
// Keine Fehlerobjekte protokollieren: SMTP-Fehler können Empfänger enthalten.
const deliverInvitationMail = async (message) => {
  try {
    await sendInvitationMail({ ...message, bucket: getStorage().bucket(), password: smtpPassword.value() });
    return "sent";
  } catch {
    console.warn("Einladungsmail nicht bestätigt; Link bleibt verfügbar.");
    return "failed";
  }
};

exports.createUserInvitation = onCall(
  {
    secrets: [smtpPassword],
    timeoutSeconds: 120,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (request) => {
    const callerUid = request.auth?.uid;
    if (!callerUid) {
      throw new HttpsError("unauthenticated", "Du bist nicht angemeldet.");
    }
    if (await getUserRole(callerUid) !== "admin") {
      throw new HttpsError("permission-denied", "Nur Admins dürfen Einladungen erstellen.");
    }

    const email = normalizeEmail(request.data?.email);
    const displayName = String(request.data?.displayName || "").trim().slice(0, 80);
    const requestedDays = Math.round(asNumber(request.data?.expiresInDays) || 7);
    const expiresInDays = Math.min(14, Math.max(1, requestedDays));
    if (!isValidEmail(email) || email.length > 160) {
      throw new HttpsError("invalid-argument", "Bitte gib eine gültige E-Mail-Adresse an.");
    }

    try {
      await getAuth().getUserByEmail(email);
      throw new HttpsError("already-exists", "Für diese E-Mail-Adresse besteht bereits ein Solvex-Konto.");
    } catch (error) {
      if (error instanceof HttpsError) throw error;
      if (error?.code !== "auth/user-not-found") throw error;
    }
    const release = await getSolvexRelease();

    const token = crypto.randomBytes(32).toString("base64url");
    const invitationRef = getFirestore().collection(INVITATION_COLLECTION).doc();
    const expiresAt = Timestamp.fromMillis(Date.now() + expiresInDays * 24 * 60 * 60 * 1000);
    const caller = await getAuth().getUser(callerUid);
    await invitationRef.set({
      email,
      displayName,
      role: "user",
      status: "pending",
      tokenHash: hashInvitationToken(token),
      createdByUid: callerUid,
      createdByEmail: normalizeEmail(caller.email),
      createdAt: FieldValue.serverTimestamp(),
      expiresAt,
    });

    const invitationUrl = `${INVITATION_BASE_URL}/${invitationRef.id}#token=${token}`;
    const mailStatus = await deliverInvitationMail({ release, email, displayName, invitationUrl });
    return {
      mailStatus,
      invitationId: invitationRef.id,
      invitationUrl: `${INVITATION_BASE_URL}/${invitationRef.id}#token=${token}`,
      email,
      displayName,
      expiresAt: expiresAt.toDate().toISOString(),
    };
  }
);

exports.inspectUserInvitation = onCall(
  {
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (request) => {
    const { invitation } = await readValidInvitation(request.data?.invitationId, request.data?.token);
    const email = normalizeEmail(invitation.email);
    const [localPart = "", domain = ""] = email.split("@");
    const maskedEmail = `${localPart.slice(0, 2)}${"•".repeat(Math.min(Math.max(localPart.length - 2, 3), 8))}@${domain}`;

    return {
      displayName: invitation.displayName || "",
      maskedEmail,
      expiresAt: invitation.expiresAt.toDate().toISOString(),
    };
  }
);

exports.acceptUserInvitation = onCall(
  {
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
    timeoutSeconds: 30,
  },
  async (request) => {
    const invitationId = String(request.data?.invitationId || "").trim();
    const token = String(request.data?.token || "").trim();
    const password = String(request.data?.password || "");
    if (password.length < 10 || password.length > 128) {
      throw new HttpsError("invalid-argument", "Das Passwort muss mindestens 10 Zeichen lang sein.");
    }

    const release = await getSolvexRelease();
    const invitationRef = getFirestore().collection(INVITATION_COLLECTION).doc(invitationId);
    let invitation;
    await getFirestore().runTransaction(async (transaction) => {
      const snapshot = await transaction.get(invitationRef);
      invitation = snapshot.exists ? snapshot.data() : null;
      if (!invitation || !tokenMatches(token, invitation.tokenHash)) {
        throw new HttpsError("not-found", "Diese Einladung ist ungültig.");
      }
      if (invitation.status !== "pending") {
        throw new HttpsError("failed-precondition", "Diese Einladung wurde bereits verwendet oder widerrufen.");
      }
      if (!invitation.expiresAt || invitation.expiresAt.toMillis() <= Date.now()) {
        throw new HttpsError("deadline-exceeded", "Diese Einladung ist abgelaufen.");
      }
      transaction.update(invitationRef, {
        status: "processing",
        processingAt: FieldValue.serverTimestamp(),
      });
    });

    let createdUser;
    try {
      createdUser = await getAuth().createUser({
        email: normalizeEmail(invitation.email),
        password,
        displayName: invitation.displayName || undefined,
        emailVerified: false,
        disabled: false,
      });

      await getFirestore().collection("users").doc(createdUser.uid).set({
        uid: createdUser.uid,
        email: normalizeEmail(invitation.email),
        role: "user",
      });

      await invitationRef.update({
        status: "accepted",
        acceptedAt: FieldValue.serverTimestamp(),
        acceptedUserUid: createdUser.uid,
        tokenHash: FieldValue.delete(),
      });
    } catch (error) {
      if (createdUser?.uid) {
        await getAuth().deleteUser(createdUser.uid).catch(() => null);
        await getFirestore().collection("users").doc(createdUser.uid).delete().catch(() => null);
      }
      await invitationRef.update({
        status: "pending",
        processingAt: FieldValue.delete(),
      }).catch(() => null);
      if (error?.code === "auth/email-already-exists") {
        throw new HttpsError("already-exists", "Für diese E-Mail-Adresse besteht bereits ein Konto.");
      }
      throw error;
    }

    // Der Anmeldetoken ist eine Zugabe, kein Bestandteil der Registrierung: Das
    // Konto ist an dieser Stelle bereits angelegt und die Einladung eingelöst.
    //
    // Diese Zeile stand ursprünglich außerhalb des obigen catch-Blocks und ohne
    // eigene Absicherung. Sie scheitert, solange das Dienstkonto die
    // Berechtigung iam.serviceAccounts.signBlob nicht besitzt, und ließ den
    // gesamten Aufruf mit INTERNAL fehlschlagen — obwohl Konto und
    // users-Dokument längst geschrieben waren und die Einladung als eingelöst
    // galt. Der Eingeladene sah eine Fehlermeldung, bekam die App nicht und
    // konnte den Link kein zweites Mal verwenden.
    let customToken = null;
    try {
      customToken = await getAuth().createCustomToken(createdUser.uid);
    } catch (error) {
      console.warn(
        "Anmeldetoken konnte nicht erstellt werden; Registrierung bleibt gültig.",
        error?.errorInfo?.code || error?.code || error
      );
    }

    return {
      success: true,
      customToken,
      email: normalizeEmail(invitation.email),
      release,
    };
  }
);

exports.listUserInvitations = onCall(
  {
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (request) => {
    const callerUid = request.auth?.uid;
    if (!callerUid || await getUserRole(callerUid) !== "admin") {
      throw new HttpsError("permission-denied", "Nur Admins dürfen Einladungen verwalten.");
    }

    const snapshot = await getFirestore()
      .collection(INVITATION_COLLECTION)
      .orderBy("createdAt", "desc")
      .limit(100)
      .get();

    return {
      invitations: snapshot.docs.map((document) => {
        const data = document.data();
        const expired = data.status === "pending" && data.expiresAt?.toMillis() <= Date.now();
        return {
          id: document.id,
          email: normalizeEmail(data.email),
          displayName: String(data.displayName || ""),
          status: expired ? "expired" : String(data.status || "pending"),
          createdAt: data.createdAt?.toDate()?.toISOString() || null,
          expiresAt: data.expiresAt?.toDate()?.toISOString() || null,
          acceptedAt: data.acceptedAt?.toDate()?.toISOString() || null,
          createdByEmail: normalizeEmail(data.createdByEmail),
        };
      }),
    };
  }
);

exports.manageUserInvitation = onCall(
  {
    secrets: [smtpPassword],
    timeoutSeconds: 120,
    region: FUNCTIONS_REGION,
    serviceAccount: SERVICE_ACCOUNT,
  },
  async (request) => {
    const callerUid = request.auth?.uid;
    if (!callerUid || await getUserRole(callerUid) !== "admin") {
      throw new HttpsError("permission-denied", "Nur Admins dürfen Einladungen verwalten.");
    }

    const invitationId = String(request.data?.invitationId || "").trim();
    const action = String(request.data?.action || "").trim();
    if (!invitationId || !["renew", "revoke", "delete"].includes(action)) {
      throw new HttpsError("invalid-argument", "Einladung oder Aktion fehlt.");
    }

    const ref = getFirestore().collection(INVITATION_COLLECTION).doc(invitationId);
    const snapshot = await ref.get();
    const invitation = snapshot.exists ? snapshot.data() : null;
    if (!invitation) {
      throw new HttpsError("not-found", "Die Einladung wurde nicht gefunden.");
    }

    if (action === "renew") {
      if (invitation.status === "accepted") {
        throw new HttpsError("failed-precondition", "Eine bereits eingelöste Einladung kann nicht erneuert werden.");
      }
      if (invitation.status === "processing") {
        throw new HttpsError("failed-precondition", "Diese Einladung wird gerade eingelöst.");
      }
      try {
        await getAuth().getUserByEmail(normalizeEmail(invitation.email));
        throw new HttpsError("already-exists", "Für diese E-Mail-Adresse besteht bereits ein Konto.");
      } catch (error) {
        if (error instanceof HttpsError) throw error;
        if (error?.code !== "auth/user-not-found") throw error;
      }
      const release = await getSolvexRelease();

      const token = crypto.randomBytes(32).toString("base64url");
      const requestedDays = Math.round(asNumber(request.data?.expiresInDays) || 7);
      const expiresInDays = Math.min(14, Math.max(1, requestedDays));
      const expiresAt = Timestamp.fromMillis(Date.now() + expiresInDays * 24 * 60 * 60 * 1000);
      await ref.update({
        status: "pending",
        tokenHash: hashInvitationToken(token),
        expiresAt,
        renewedAt: FieldValue.serverTimestamp(),
        renewedByUid: callerUid,
        processingAt: FieldValue.delete(),
        revokedAt: FieldValue.delete(),
      });
      const invitationUrl = `${INVITATION_BASE_URL}/${invitationId}#token=${token}`;
      const mailStatus = await deliverInvitationMail({ release, email: normalizeEmail(invitation.email), displayName: invitation.displayName, invitationUrl });
      return {
        mailStatus,
        success: true,
        invitationUrl: `${INVITATION_BASE_URL}/${invitationId}#token=${token}`,
        email: normalizeEmail(invitation.email),
        displayName: String(invitation.displayName || ""),
        expiresAt: expiresAt.toDate().toISOString(),
      };
    }

    if (action === "revoke") {
      if (invitation.status === "accepted") {
        throw new HttpsError("failed-precondition", "Eine eingelöste Einladung kann nicht widerrufen werden.");
      }
      if (invitation.status === "processing") {
        throw new HttpsError("failed-precondition", "Diese Einladung wird gerade eingelöst.");
      }
      await ref.update({
        status: "revoked",
        revokedAt: FieldValue.serverTimestamp(),
        revokedByUid: callerUid,
        tokenHash: FieldValue.delete(),
        processingAt: FieldValue.delete(),
      });
      return { success: true };
    }

    if (invitation.status === "processing") {
      throw new HttpsError("failed-precondition", "Diese Einladung wird gerade eingelöst und kann nicht gelöscht werden.");
    }
    await ref.delete();
    return { success: true };
  }
);
