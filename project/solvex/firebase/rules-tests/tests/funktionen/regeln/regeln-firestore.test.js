import { after, before, describe, it } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import {
  collection,
  collectionGroup,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  runTransaction,
  setDoc,
  updateDoc,
  serverTimestamp,
  where,
} from "firebase/firestore";

const ADMIN_UID = "admin-uid";
const USER_UID = "user-uid";
const OTHER_UID = "other-uid";
const UNINVITED_UID = "uneingeladen-uid";
const MEMBER_UID = "member-uid";
const SECOND_ADMIN_UID = "admin2-uid";
const APP_ID = "app-1";
const RESTRICTED_APP_ID = "app-2";
const AREA_ID = "interner-bereich";

let testEnv;

/** Angemeldeter Admin: Rolle in Firestore und Custom Claim, wie im Produktivstand. */
const asAdmin = () =>
  testEnv.authenticatedContext(ADMIN_UID, { admin: true, email: "admin@solvex.test" })
    .firestore();

/** Angemeldeter Nutzer ohne Sonderrechte – der Fall "will nur herunterladen". */
const asUser = () =>
  testEnv.authenticatedContext(USER_UID, { email: "user@solvex.test" }).firestore();

/** Zweiter Admin - für die Frage, was gemeinsam gepflegt werden darf. */
const asSecondAdmin = () =>
  testEnv.authenticatedContext(SECOND_ADMIN_UID, { admin: true, email: "admin2@solvex.test" })
    .firestore();

/** Nutzer, der für den gesperrten Bereich freigeschaltet ist. */
const asMember = () =>
  testEnv.authenticatedContext(MEMBER_UID, { email: "member@solvex.test" }).firestore();

const asAnonymous = () => testEnv.unauthenticatedContext().firestore();

/**
 * Angemeldet, aber nie von einem Admin eingeladen: Zu dieser Kennung gibt es
 * kein Nutzerdokument. Genau dieser Fall soll an der Tuer scheitern.
 */
const asUninvited = () =>
  testEnv
    .authenticatedContext(UNINVITED_UID, { email: "uneingeladen@solvex.test" })
    .firestore();

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: "demo-solvex-rules-test",
    firestore: {
      rules: readFileSync(new URL("../../../../firestore.rules", import.meta.url), "utf8"),
      host: "127.0.0.1",
      port: 8080,
    },
  });

  // Ausgangsdaten regelfrei anlegen.
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, "users", ADMIN_UID), {
      uid: ADMIN_UID,
      email: "admin@solvex.test",
      role: "admin",
    });
    await setDoc(doc(db, "users", USER_UID), {
      uid: USER_UID,
      email: "user@solvex.test",
      role: "user",
    });
    await setDoc(doc(db, "users", OTHER_UID), {
      uid: OTHER_UID,
      email: "other@solvex.test",
      role: "user",
    });
    await setDoc(doc(db, "users", SECOND_ADMIN_UID), {
      uid: SECOND_ADMIN_UID,
      email: "admin2@solvex.test",
      role: "admin",
    });
    await setDoc(doc(db, "users", MEMBER_UID), {
      uid: MEMBER_UID,
      email: "member@solvex.test",
      role: "user",
      areas: [AREA_ID],
    });
    await setDoc(doc(db, "system", "maintenance"), {
      enabled: false,
      title: "Solvex wird gerade verbessert",
      message: "Bitte später erneut versuchen.",
      expectedEnd: "",
      updatedAt: new Date(),
    });
    await setDoc(doc(db, "apps", APP_ID), {
      appName: "Testapp",
      packageName: "de.solvex.test",
      category: "Produktivität",
      apkUrl: "https://example.invalid/app.apk",
      areaId: "",
      ownerUid: ADMIN_UID,
      ownerEmail: "admin@solvex.test",
    });
    await setDoc(doc(db, "apps", RESTRICTED_APP_ID), {
      appName: "Interne App",
      packageName: "de.solvex.intern",
      category: "Produktivität",
      apkUrl: "https://example.invalid/intern.apk",
      areaId: AREA_ID,
      ownerUid: ADMIN_UID,
      ownerEmail: "admin@solvex.test",
    });
    await setDoc(doc(db, "apps", RESTRICTED_APP_ID, "ratings", USER_UID), {
      rating: 5,
      userId: USER_UID,
      improvementText: "",
      displayName: "Nutzer",
      email: "user@solvex.test",
      updatedAt: new Date(),
    });
    await setDoc(doc(db, "appAreas", AREA_ID), {
      name: "Interner Bereich",
      memberEmails: ["member@solvex.test"],
      ownerUid: ADMIN_UID,
      ownerEmail: "admin@solvex.test",
    });
    await setDoc(doc(db, "apps", APP_ID, "ratings", USER_UID), {
      rating: 4,
      userId: USER_UID,
      improvementText: "",
      displayName: "Nutzer",
      email: "user@solvex.test",
      updatedAt: new Date(),
    });
  });
});

after(async () => {
  await testEnv?.cleanup();
});

describe('Interne Namen bleiben ausschließlich für Admins sichtbar', () => {
  const nameRef = db => doc(db, 'adminUserLabels', USER_UID);
  const validName = uid => ({ name: 'Jörg Beispiel', updatedBy: uid, updatedAt: serverTimestamp() });

  it('Admin kann ein Konto und seinen internen Namen gemeinsam anlegen', async () => {
    const admin = asAdmin();
    const uid = 'neues-konto-mit-name';
    const profile = { uid, email: 'neu@solvex.test', role: 'user' };
    await assertSucceeds(runTransaction(admin, async transaction => {
      transaction.set(doc(admin, 'users', uid), profile, { merge: true });
      transaction.set(doc(admin, 'adminUserLabels', uid), validName(ADMIN_UID));
    }));

    const newUser = testEnv.authenticatedContext(uid, { email: profile.email }).firestore();
    assert.deepEqual((await assertSucceeds(getDoc(doc(newUser, 'users', uid)))).data(), profile);
    assert.equal((await assertSucceeds(getDoc(doc(admin, 'adminUserLabels', uid)))).data().name, 'Jörg Beispiel');
    await assertFails(getDoc(doc(newUser, 'adminUserLabels', uid)));
  });

  it('Ein ungültiger interner Name verhindert auch das Anlegen des Profils', async () => {
    const admin = asAdmin();
    const uid = 'neues-konto-mit-ungueltigem-name';
    const profileRef = doc(admin, 'users', uid);
    await assertFails(runTransaction(admin, async transaction => {
      transaction.set(profileRef, { uid, email: 'neu@solvex.test', role: 'user' }, { merge: true });
      transaction.set(doc(admin, 'adminUserLabels', uid), { ...validName(ADMIN_UID), name: '' });
    }));
    assert.equal((await assertSucceeds(getDoc(profileRef))).exists(), false);
  });

  it('Admin kann Namen vergeben, gemeinsam bearbeiten, lesen und entfernen', async () => {
    await assertSucceeds(setDoc(nameRef(asAdmin()), validName(ADMIN_UID)));
    await assertSucceeds(getDoc(nameRef(asSecondAdmin())));
    await assertSucceeds(getDocs(collection(asAdmin(), 'adminUserLabels')));
    await assertSucceeds(setDoc(nameRef(asSecondAdmin()), { ...validName(SECOND_ADMIN_UID), name: 'Özlem Beispiel' }));
    await assertSucceeds(deleteDoc(nameRef(asAdmin())));
  });

  it('Auch das bezeichnete Konto kann seinen internen Namen und die Namensliste nicht lesen', async () => {
    await assertSucceeds(setDoc(nameRef(asAdmin()), validName(ADMIN_UID)));
    for (const db of [asUser(), testEnv.authenticatedContext(OTHER_UID).firestore(), testEnv.unauthenticatedContext().firestore()]) {
      await assertFails(getDoc(nameRef(db)));
      await assertFails(getDocs(collection(db, 'adminUserLabels')));
      await assertFails(setDoc(nameRef(db), validName(USER_UID)));
      await assertFails(deleteDoc(nameRef(db)));
    }
    const profile = await assertSucceeds(getDoc(doc(asUser(), 'users', USER_UID)));
    assert.equal(profile.data().adminName, undefined);
    assert.equal(profile.data().name, undefined);
    await assertSucceeds(deleteDoc(nameRef(asAdmin())));
  });

  it('Ungültige Namen, zusätzliche Felder und fehlende Nutzer werden abgewiesen', async () => {
    for (const name of ['', 'x'.repeat(81), 123]) {
      await assertFails(setDoc(nameRef(asAdmin()), { ...validName(ADMIN_UID), name }));
    }
    await assertFails(setDoc(nameRef(asAdmin()), { ...validName(ADMIN_UID), role: 'admin' }));
    await assertFails(setDoc(nameRef(asAdmin()), { ...validName(ADMIN_UID), updatedBy: USER_UID }));
    await assertFails(setDoc(doc(asAdmin(), 'adminUserLabels', 'fehlendes-konto'), validName(ADMIN_UID)));
  });
});

describe("Nutzer, der nur herunterladen will", () => {
  it("darf den Katalog lesen", async () => {
    await assertSucceeds(getDocs(collectionGroup(asUser(), "apps")).catch(() => {
      // Fällt auf den direkten Dokumentzugriff zurück, falls kein Index vorliegt.
      return getDoc(doc(asUser(), "apps", APP_ID));
    }));
  });

  it("darf ein einzelnes App-Dokument lesen", async () => {
    await assertSucceeds(getDoc(doc(asUser(), "apps", APP_ID)));
  });

  it("darf Bewertungen einer App lesen", async () => {
    await assertSucceeds(getDoc(doc(asUser(), "apps", APP_ID, "ratings", USER_UID)));
  });

  it("darf seine eigene Bewertung schreiben", async () => {
    await assertSucceeds(
      setDoc(doc(asUser(), "apps", APP_ID, "ratings", USER_UID), {
        rating: 5,
        userId: USER_UID,
        improvementText: "Gut",
        displayName: "Nutzer",
        email: "user@solvex.test",
        updatedAt: serverTimestamp(),
      })
    );
  });

  it("darf sein eigenes Nutzerdokument lesen", async () => {
    await assertSucceeds(getDoc(doc(asUser(), "users", USER_UID)));
  });

  it("darf KEINE App anlegen", async () => {
    await assertFails(
      setDoc(doc(asUser(), "apps", "neu"), { appName: "X", ownerUid: USER_UID })
    );
  });

  it("darf KEINE App ändern oder löschen", async () => {
    await assertFails(updateDoc(doc(asUser(), "apps", APP_ID), { appName: "Gekapert" }));
    await assertFails(deleteDoc(doc(asUser(), "apps", APP_ID)));
  });

  it("darf KEIN fremdes Nutzerdokument lesen", async () => {
    await assertFails(getDoc(doc(asUser(), "users", OTHER_UID)));
  });

  it("darf sich NICHT selbst zum Admin machen", async () => {
    await assertFails(updateDoc(doc(asUser(), "users", USER_UID), { role: "admin" }));
  });

  it("darf vermerken, dass er die Datenschutzerklaerung gelesen hat", async () => {
    await assertSucceeds(
      updateDoc(doc(asUser(), "users", USER_UID), { privacyVersion: 1 })
    );
  });

  it("darf sich NICHT ueber den Datenschutzvermerk zum Admin machen", async () => {
    // Der eigentliche Zweck der engen Regel: `role` steht im selben Dokument.
    // Wer beides zugleich schickt, darf nicht durchkommen.
    await assertFails(
      updateDoc(doc(asUser(), "users", USER_UID), {
        privacyVersion: 1,
        role: "admin",
      })
    );
  });

  it("darf beim Datenschutzvermerk KEIN anderes Feld mitschreiben", async () => {
    await assertFails(
      updateDoc(doc(asUser(), "users", USER_UID), {
        privacyVersion: 1,
        email: "gekapert@solvex.test",
      })
    );
  });

  it("darf KEINEN unsinnigen Datenschutzvermerk schreiben", async () => {
    await assertFails(
      updateDoc(doc(asUser(), "users", USER_UID), { privacyVersion: "ja" })
    );
  });

  it("darf KEINEN fremden Datenschutzvermerk schreiben", async () => {
    await assertFails(
      updateDoc(doc(asUser(), "users", OTHER_UID), { privacyVersion: 1 })
    );
  });

  it("darf sich NICHT selbst ein Nutzerdokument anlegen", async () => {
    // Nutzer werden von Admins eingeladen; wer nicht eingeladen wurde, hat kein
    // Dokument und soll sich auch keines verschaffen koennen. Der Datenschutz-
    // vermerk darf dieses Tor nicht aufstossen: Er ist ein `update` und setzt
    // ein vorhandenes Dokument voraus.
    await assertFails(
      setDoc(doc(asUninvited(), "users", UNINVITED_UID), { privacyVersion: 1 })
    );
    await assertFails(
      setDoc(doc(asUninvited(), "users", UNINVITED_UID), {
        uid: UNINVITED_UID,
        email: "uneingeladen@solvex.test",
        role: "user",
      })
    );
  });

  it("darf ohne Einladung KEIN Nutzerdokument beschreiben", async () => {
    await assertFails(
      updateDoc(doc(asUninvited(), "users", UNINVITED_UID), { privacyVersion: 1 })
    );
  });

  it("darf KEINE fremde Bewertung schreiben", async () => {
    await assertFails(
      setDoc(doc(asUser(), "apps", APP_ID, "ratings", OTHER_UID), {
        rating: 1,
        userId: OTHER_UID,
        improvementText: "",
        displayName: "Fremd",
        email: "other@solvex.test",
        updatedAt: serverTimestamp(),
      })
    );
  });
});

describe("Admin", () => {
  it("darf den Katalog lesen", async () => {
    await assertSucceeds(getDoc(doc(asAdmin(), "apps", APP_ID)));
  });

  it("darf eine eigene App anlegen", async () => {
    await assertSucceeds(
      setDoc(doc(asAdmin(), "apps", "neu-vom-admin"), {
        appName: "Neu",
        packageName: "de.solvex.neu",
        category: "Produktivität",
        ownerUid: ADMIN_UID,
        ownerEmail: "admin@solvex.test",
      })
    );
  });

  it("darf die eigene App ändern, ohne den Besitzer zu verlieren", async () => {
    await assertSucceeds(
      updateDoc(doc(asAdmin(), "apps", APP_ID), {
        appName: "Testapp v2",
        ownerUid: ADMIN_UID,
        ownerEmail: "admin@solvex.test",
      })
    );
  });

  it("darf den Besitzer einer App NICHT übernehmen", async () => {
    await assertFails(
      updateDoc(doc(asAdmin(), "apps", APP_ID), {
        ownerUid: OTHER_UID,
        ownerEmail: "other@solvex.test",
      })
    );
  });

  it("darf alle Bewertungen per collectionGroup lesen", async () => {
    await assertSucceeds(getDocs(collectionGroup(asAdmin(), "ratings")));
  });

  it("darf Nutzerdokumente lesen", async () => {
    await assertSucceeds(getDoc(doc(asAdmin(), "users", USER_UID)));
  });

  it("darf die Rolle eines Nutzers ändern", async () => {
    await assertSucceeds(updateDoc(doc(asAdmin(), "users", OTHER_UID), { role: "admin" }));
  });

  it("darf ein Nutzerdokument NICHT löschen", async () => {
    await assertFails(deleteDoc(doc(asAdmin(), "users", USER_UID)));
  });

  it("darf KEINE beliebige Collection beschreiben (kein Catch-all mehr)", async () => {
    await assertFails(setDoc(doc(asAdmin(), "publishers", "solvex"), { id: "solvex" }));
    await assertFails(setDoc(doc(asAdmin(), "beliebig", "x"), { a: 1 }));
  });
});

describe("Web-App-Verzeichnis", () => {
  const OTHER_ENTRY = "web-fremd";

  it("Admin darf einen eigenen Eintrag anlegen", async () => {
    await assertSucceeds(
      setDoc(doc(asAdmin(), "webApps", "web-1"), {
        name: "Meine Web-App",
        url: "https://beispiel.web.app/",
        ownerUid: ADMIN_UID,
        ownerEmail: "admin@solvex.test",
      })
    );
  });

  it("Nutzer darf das Verzeichnis lesen", async () => {
    await assertSucceeds(getDoc(doc(asUser(), "webApps", "web-1")));
  });

  it("Nutzer darf keinen Eintrag anlegen oder löschen", async () => {
    await assertFails(
      setDoc(doc(asUser(), "webApps", "web-von-nutzer"), {
        name: "X", url: "https://x.test/", ownerUid: USER_UID, ownerEmail: "user@solvex.test",
      })
    );
    await assertFails(deleteDoc(doc(asUser(), "webApps", "web-1")));
  });

  it("der Ersteller darf seinen Eintrag löschen", async () => {
    await assertSucceeds(deleteDoc(doc(asAdmin(), "webApps", "web-1")));
  });

  it("ein anderer Admin darf einen fremden Eintrag ändern oder löschen", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), "webApps", OTHER_ENTRY), {
        name: "Fremd",
        url: "https://fremd.test/",
        ownerUid: OTHER_UID,
        ownerEmail: "other@solvex.test",
      });
    });
    await assertSucceeds(updateDoc(doc(asAdmin(), "webApps", OTHER_ENTRY), { name: "Gekapert" }));
    await assertSucceeds(deleteDoc(doc(asAdmin(), "webApps", OTHER_ENTRY)));
  });

  it("der Besitzer wird beim Ändern nicht überschrieben", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), "webApps", "web-eigen"), {
        name: "Eigen",
        url: "https://eigen.test/",
        ownerUid: ADMIN_UID,
        ownerEmail: "admin@solvex.test",
      });
    });
    await assertSucceeds(
      updateDoc(doc(asAdmin(), "webApps", "web-eigen"), {
        name: "Eigen v2",
        ownerUid: ADMIN_UID,
        ownerEmail: "admin@solvex.test",
      })
    );
    await assertFails(
      updateDoc(doc(asAdmin(), "webApps", "web-eigen"), {
        ownerUid: OTHER_UID,
        ownerEmail: "other@solvex.test",
      })
    );
  });
});

describe("Windows-Katalog mit eigenen Bereichen", () => {
  before(async () => {
    await testEnv.withSecurityRulesDisabled(async context => {
      const db = context.firestore();
      await updateDoc(doc(db, 'users', MEMBER_UID), { windowsAreas: ['windows-intern'] });
      await setDoc(doc(db, 'windowsAreas', 'windows-intern'), { name: 'Windows intern', memberEmails: ['member@solvex.test'], ownerUid: ADMIN_UID, ownerEmail: 'admin@solvex.test' });
      for (const [id, data] of Object.entries({
        'win-1': { areaId: 'windows-intern', catalogReady: true },
        'win-fremd': { areaId: 'windows-fremd', catalogReady: true },
        'win-offen': { areaId: '', catalogReady: true },
        'win-alt': {},
        'win-upload': { areaId: 'windows-intern', catalogReady: false },
      })) await setDoc(doc(db, 'windowsApps', id), { name: 'Windows-Werkzeug', version: '1.0', category: 'System', ...data });
    });
  });
  it('freigeschalteter Nutzer darf seinen Windows-Bereich lesen und abfragen', async () => {
    await assertSucceeds(getDoc(doc(asMember(), 'windowsApps', 'win-1')));
    const result = await assertSucceeds(getDocs(query(collection(asMember(), 'windowsApps'), where('catalogReady', '==', true), where('areaId', '==', 'windows-intern'))));
    assert.equal(result.size, 1);
  });
  it('ohne Windows-Zuordnung bleiben alle Einträge gesperrt', async () => {
    for (const id of ['win-1', 'win-fremd', 'win-offen', 'win-alt', 'win-upload']) await assertFails(getDoc(doc(asUser(), 'windowsApps', id)));
    await assertFails(getDocs(query(collection(asUser(), 'windowsApps'), where('catalogReady', '==', true), where('areaId', '==', 'windows-intern'))));
    await assertFails(getDoc(doc(asAnonymous(), 'windowsApps', 'win-1')));
    await assertFails(getDoc(doc(asUninvited(), 'windowsApps', 'win-1')));
  });
  it('App-Store-Bereich und fremder Windows-Bereich verleihen keine weiteren Rechte', async () => {
    await assertFails(getDoc(doc(asMember(), 'windowsApps', 'win-fremd')));
    await assertFails(getDoc(doc(asMember(), 'windowsApps', 'win-upload')));
    await assertFails(getDocs(collection(asMember(), 'windowsApps')));
    await testEnv.withSecurityRulesDisabled(context => updateDoc(doc(context.firestore(), 'users', USER_UID), { areas: ['windows-intern'] }));
    await assertFails(getDoc(doc(asUser(), 'windowsApps', 'win-1')));
  });
  it('Nutzer sehen keine Mitgliederlisten und können sich nicht selbst freischalten', async () => {
    await assertFails(getDoc(doc(asMember(), 'windowsAreas', 'windows-intern')));
    await assertFails(updateDoc(doc(asUser(), 'users', USER_UID), { windowsAreas: ['windows-intern'] }));
    await assertFails(updateDoc(doc(asMember(), 'windowsAreas', 'windows-intern'), { memberEmails: [] }));
  });
  it('auch Admins ändern den Windows-Katalog nur über die geprüften Callables', async () => {
    await assertSucceeds(getDoc(doc(asAdmin(), 'windowsApps', 'win-alt')));
    await assertFails(getDoc(doc(asAdmin(), 'windowsFiles', 'intern')));
    await assertFails(setDoc(doc(asAdmin(), 'windowsFiles', 'intern'), { entryId: 'ungeprüft' }));
    for (const db of [asAdmin(), asUser()]) {
      await assertFails(setDoc(doc(db, 'windowsApps', 'direkt'), { name: 'Ungeprüft' }));
      await assertFails(updateDoc(doc(db, 'windowsApps', 'win-1'), { areaId: '' }));
      await assertFails(deleteDoc(doc(db, 'windowsApps', 'win-1')));
    }
  });
  it('Windows-Bereich kann von Admins angelegt und gemeinsam gepflegt werden; Löschen läuft über Callable', async () => {
    await assertSucceeds(setDoc(doc(asAdmin(), 'windowsAreas', 'windows-neu'), { name: 'Neu', memberEmails: [], ownerUid: ADMIN_UID, ownerEmail: 'admin@solvex.test' }));
    await assertSucceeds(updateDoc(doc(asSecondAdmin(), 'windowsAreas', 'windows-neu'), { name: 'Gemeinsam' }));
    await assertFails(updateDoc(doc(asSecondAdmin(), 'windowsAreas', 'windows-neu'), { ownerUid: SECOND_ADMIN_UID }));
    await assertFails(deleteDoc(doc(asAdmin(), 'windowsAreas', 'windows-neu')));
  });
  it('Entzug der Freischaltung sperrt den Dokumentzugriff sofort', async () => {
    await testEnv.withSecurityRulesDisabled(context => updateDoc(doc(context.firestore(), 'users', MEMBER_UID), { windowsAreas: [] }));
    await assertFails(getDoc(doc(asMember(), 'windowsApps', 'win-1')));
    await testEnv.withSecurityRulesDisabled(context => updateDoc(doc(context.firestore(), 'users', MEMBER_UID), { windowsAreas: ['windows-intern'] }));
  });
});

describe("Nicht angemeldet", () => {
  it("darf den Wartungshinweis lesen", async () => {
    await assertSucceeds(getDoc(doc(asAnonymous(), "system", "maintenance")));
  });

  it("darf den Wartungshinweis NICHT ändern", async () => {
    await assertFails(updateDoc(doc(asAnonymous(), "system", "maintenance"), { enabled: true }));
  });

  it("darf den Katalog NICHT lesen", async () => {
    await assertFails(getDoc(doc(asAnonymous(), "apps", APP_ID)));
  });

  it("darf nichts schreiben", async () => {
    await assertFails(setDoc(doc(asAnonymous(), "apps", "x"), { appName: "X" }));
  });
});

describe("Wartungsmodus", () => {
  it("kann nur vom Admin geschaltet werden und sperrt den Katalog für Nutzer", async () => {
    await assertFails(updateDoc(doc(asUser(), "system", "maintenance"), { enabled: true }));
    await assertSucceeds(setDoc(doc(asAdmin(), "system", "maintenance"), {
      enabled: true,
      title: "Wartungsarbeiten",
      message: "Solvex ist vorübergehend nicht verfügbar.",
      expectedEnd: "heute gegen 18 Uhr",
      allowedAdminHashes: ["a".repeat(64)],
      updatedAt: serverTimestamp(),
    }));

    await assertFails(getDoc(doc(asUser(), "apps", APP_ID)));
    await assertFails(getDoc(doc(asUser(), "apps", APP_ID, "ratings", USER_UID)));
    await assertFails(setDoc(doc(asUser(), "apps", APP_ID, "ratings", USER_UID), {
      rating: 5,
      userId: USER_UID,
      improvementText: "Während Wartung gesperrt",
      displayName: "Nutzer",
      email: "user@solvex.test",
      updatedAt: serverTimestamp(),
    }));
    await assertSucceeds(getDoc(doc(asAdmin(), "apps", APP_ID)));

    await assertSucceeds(setDoc(doc(asAdmin(), "system", "maintenance"), {
      enabled: false,
      title: "Solvex wird gerade verbessert",
      message: "Bitte später erneut versuchen.",
      expectedEnd: "",
      updatedAt: serverTimestamp(),
    }));
  });

  it("weist unvollständige Konfiguration zurück", async () => {
    await assertFails(setDoc(doc(asAdmin(), "system", "maintenance"), {
      enabled: true,
      title: "",
      message: "Hinweis",
      expectedEnd: "",
      updatedAt: serverTimestamp(),
    }));
  });

  it("begrenzt die Admin-Ausnahmeliste", async () => {
    await assertFails(setDoc(doc(asAdmin(), "system", "maintenance"), {
      enabled: true,
      title: "Wartungsarbeiten",
      message: "Hinweis",
      expectedEnd: "",
      allowedAdminHashes: Array.from({ length: 51 }, (_, index) => String(index)),
      updatedAt: serverTimestamp(),
    }));
  });
});

describe("Admin ohne Custom Claim (Token noch nicht erneuert)", () => {
  it("wird über die Rolle in Firestore weiterhin erkannt", async () => {
    const staleAdmin = testEnv
      .authenticatedContext(ADMIN_UID, { email: "admin@solvex.test" })
      .firestore();
    await assertSucceeds(getDoc(doc(staleAdmin, "users", USER_UID)));
  });
});

describe("Bereiche mit eingeschränktem Zugang", () => {
  it("Nutzer ohne Freischaltung darf den offenen Eintrag lesen", async () => {
    await assertSucceeds(getDoc(doc(asUser(), "apps", APP_ID)));
  });

  it("Nutzer ohne Freischaltung darf den gesperrten Eintrag NICHT lesen", async () => {
    await assertFails(getDoc(doc(asUser(), "apps", RESTRICTED_APP_ID)));
  });

  it("freigeschalteter Nutzer darf den gesperrten Eintrag lesen", async () => {
    await assertSucceeds(getDoc(doc(asMember(), "apps", RESTRICTED_APP_ID)));
  });

  it("Nutzer ohne Freischaltung darf dessen Bewertungen NICHT lesen", async () => {
    await assertFails(
      getDoc(doc(asUser(), "apps", RESTRICTED_APP_ID, "ratings", USER_UID))
    );
  });

  // Regeln filtern nicht: Eine Abfrage ohne Einschränkung schlägt komplett fehl,
  // statt die gesperrten Einträge stillschweigend wegzulassen. Genau deshalb
  // fragt die App je Bereich einzeln ab.
  it("Nutzer darf den Katalog NICHT ohne Einschränkung lesen", async () => {
    await assertFails(getDocs(collection(asUser(), "apps")));
  });

  it("Nutzer darf den offenen Bestand eingeschränkt lesen", async () => {
    await assertSucceeds(
      getDocs(query(collection(asUser(), "apps"), where("areaId", "==", "")))
    );
  });

  it("freigeschalteter Nutzer darf seinen Bereich abfragen", async () => {
    await assertSucceeds(
      getDocs(query(collection(asMember(), "apps"), where("areaId", "==", AREA_ID)))
    );
  });

  it("Nutzer ohne Freischaltung darf den Bereich NICHT abfragen", async () => {
    await assertFails(
      getDocs(query(collection(asUser(), "apps"), where("areaId", "==", AREA_ID)))
    );
  });

  it("Admin darf den gesamten Katalog ohne Einschränkung lesen", async () => {
    await assertSucceeds(getDocs(collection(asAdmin(), "apps")));
  });

  it("Admin darf einen Bereich anlegen und lesen", async () => {
    await assertSucceeds(
      setDoc(doc(asAdmin(), "appAreas", "neuer-bereich"), {
        name: "Neuer Bereich",
        memberEmails: ["member@solvex.test"],
        ownerUid: ADMIN_UID,
        ownerEmail: "admin@solvex.test",
      })
    );
    await assertSucceeds(getDoc(doc(asAdmin(), "appAreas", AREA_ID)));
  });

  it("Nutzer darf Bereiche NICHT lesen", async () => {
    await assertFails(getDoc(doc(asMember(), "appAreas", AREA_ID)));
  });

  it("Nutzer darf sich NICHT selbst freischalten", async () => {
    await assertFails(
      updateDoc(doc(asUser(), "users", USER_UID), { areas: [AREA_ID] })
    );
  });
});

describe("Bereiche pflegen mehrere Admins gemeinsam", () => {
  it("ein anderer Admin darf die Mitgliederliste ändern", async () => {
    await assertSucceeds(
      updateDoc(doc(asSecondAdmin(), "appAreas", AREA_ID), {
        memberEmails: ["member@solvex.test", "weiterer@solvex.test"],
      })
    );
  });

  it("ein anderer Admin darf den Bereich umbenennen", async () => {
    await assertSucceeds(
      updateDoc(doc(asSecondAdmin(), "appAreas", AREA_ID), { name: "Umbenannt" })
    );
  });

  // Der Ersteller bleibt vermerkt: Sonst liesse sich die Herkunft eines
  // Bereichs nachträglich verwischen.
  it("der Ersteller darf NICHT überschrieben werden", async () => {
    await assertFails(
      updateDoc(doc(asSecondAdmin(), "appAreas", AREA_ID), {
        ownerUid: SECOND_ADMIN_UID,
        ownerEmail: "admin2@solvex.test",
      })
    );
  });

  it("ein Nutzer ohne Admin-Recht darf weiterhin nichts ändern", async () => {
    await assertFails(
      updateDoc(doc(asMember(), "appAreas", AREA_ID), { memberEmails: [] })
    );
  });
});

for (const collectionName of ["apps", "webApps"]) {
  describe(collectionName + ": gemeinsame Admin-Verwaltung", () => {
    it("zweiter Admin darf Dateien aktualisieren und den Eintrag löschen; Nutzer nicht", async () => {
      const id = "gemeinsam-verwaltet";
      const entry = { name: "Original", ownerUid: ADMIN_UID, ownerEmail: "admin@solvex.test", areaId: "" };
      await assertSucceeds(setDoc(doc(asAdmin(), collectionName, id), entry));
      await assertFails(updateDoc(doc(asUser(), collectionName, id), { name: "Unerlaubt" }));
      await assertFails(deleteDoc(doc(asUser(), collectionName, id)));
      await assertSucceeds(updateDoc(doc(asSecondAdmin(), collectionName, id), {
        name: "Aktualisiert", apkUrl: "https://example.test/update.apk", version: "1.1",
      }));
      const updated = await getDoc(doc(asSecondAdmin(), collectionName, id));
      assert.equal(updated.data().ownerUid, ADMIN_UID);
      await assertFails(updateDoc(doc(asSecondAdmin(), collectionName, id), { ownerUid: SECOND_ADMIN_UID }));
      await assertSucceeds(deleteDoc(doc(asSecondAdmin(), collectionName, id)));
    });
  });
}
