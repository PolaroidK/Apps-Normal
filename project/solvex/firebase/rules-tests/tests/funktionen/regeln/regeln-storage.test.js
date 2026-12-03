import { after, before, describe, it } from "node:test";
import { readFileSync } from "node:fs";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import { getBytes, ref, uploadBytes, deleteObject } from "firebase/storage";

const ADMIN_UID = "admin-uid";
const USER_UID = "user-uid";

let testEnv;

/** Admin mit Custom Claim – so sieht das Token nach syncAdminClaim aus. */
const asAdmin = () =>
  testEnv.authenticatedContext(ADMIN_UID, { admin: true }).storage();

/** Nutzer ohne Claim – der Fall "will nur herunterladen". */
const asUser = () => testEnv.authenticatedContext(USER_UID, {}).storage();

/** Konto, das über den Custom Claim für einen Bereich freigeschaltet ist. */
const asMember = () =>
  testEnv.authenticatedContext("member-uid", { areas: ["interner-bereich"] }).storage();

/** Konto, das nur für einen anderen Bereich freigeschaltet ist. */
const asOtherMember = () =>
  testEnv.authenticatedContext("other-member-uid", { areas: ["anderer-bereich"] }).storage();

const asAnonymous = () => testEnv.unauthenticatedContext().storage();

const bytes = new Uint8Array([1, 2, 3, 4]);

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: "demo-solvex-rules-test",
    storage: {
      rules: readFileSync(new URL("../../../../storage.rules", import.meta.url), "utf8"),
      host: "127.0.0.1",
      port: 9199,
    },
  });

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const storage = context.storage();
    await uploadBytes(ref(storage, "apks/vorhanden.apk"), bytes, {
      customMetadata: { ownerUid: ADMIN_UID },
    });
    await uploadBytes(ref(storage, "icons/vorhanden.png"), bytes, {
      customMetadata: { ownerUid: ADMIN_UID },
    });
    await uploadBytes(ref(storage, "restricted/interner-bereich/intern.apk"), bytes, {
      customMetadata: { ownerUid: ADMIN_UID },
    });
  });
});

after(async () => {
  await testEnv?.cleanup();
});

describe("Nutzer, der nur herunterladen will", () => {
  it("darf eine APK lesen", async () => {
    await assertSucceeds(getBytes(ref(asUser(), "apks/vorhanden.apk")));
  });

  it("darf ein Icon lesen", async () => {
    await assertSucceeds(getBytes(ref(asUser(), "icons/vorhanden.png")));
  });

  it("darf NICHT hochladen", async () => {
    await assertFails(uploadBytes(ref(asUser(), "apks/geschmuggelt.apk"), bytes));
  });

  it("darf NICHT löschen", async () => {
    await assertFails(deleteObject(ref(asUser(), "apks/vorhanden.apk")));
  });

  it("darf keinen unbekannten Ordner lesen", async () => {
    await assertFails(getBytes(ref(asUser(), "geheim/datei.txt")));
  });
});

describe("Admin", () => {
  it("darf in die bekannten Ordner hochladen", async () => {
    await assertSucceeds(
      uploadBytes(ref(asAdmin(), "apks/neu.apk"), bytes, {
        customMetadata: { ownerUid: ADMIN_UID },
      })
    );
    await assertSucceeds(
      uploadBytes(ref(asAdmin(), "screenshots/neu.png"), bytes, {
        customMetadata: { ownerUid: ADMIN_UID },
      })
    );
  });

  it("darf eine eigene Datei löschen", async () => {
    await assertSucceeds(deleteObject(ref(asAdmin(), "icons/vorhanden.png")));
  });

  it("darf NICHT in einen unbekannten Ordner hochladen", async () => {
    await assertFails(uploadBytes(ref(asAdmin(), "beliebig/datei.bin"), bytes));
  });
});

describe("Windows-Ablage im Storage", () => {
  it("Admin darf ein ZIP ablegen und wieder lesen", async () => {
    await assertSucceeds(
      uploadBytes(ref(asAdmin(), "windows/werkzeug.zip"), bytes, {
        customMetadata: { ownerUid: ADMIN_UID },
      })
    );
    await assertSucceeds(getBytes(ref(asAdmin(), "windows/werkzeug.zip")));
  });

  it("Nutzer darf die Windows-Ablage NICHT lesen", async () => {
    // Anders als apks und icons ist windows ein reiner Verwaltungsordner.
    await assertFails(getBytes(ref(asUser(), "windows/werkzeug.zip")));
  });

  it("Nutzer darf dort nicht ablegen", async () => {
    await assertFails(uploadBytes(ref(asUser(), "windows/eigenes.zip"), bytes));
  });
});

describe('Windows-Dateirechte', () => {
  const member = () => testEnv.authenticatedContext('windows-member', { windowsAreas: ['windows-intern'] }).storage();
  const path = 'windows/bereich.zip';
  before(async () => testEnv.withSecurityRulesDisabled(context => uploadBytes(ref(context.storage(), path), bytes,
    { customMetadata: { windowsAreaId: 'windows-intern', windowsCatalogReady: 'true' } })));
  it('nur passende Windows-Freischaltung öffnet die Datei', async () => {
    await assertSucceeds(getBytes(ref(member(), path)));
    await assertFails(getBytes(ref(asUser(), path)));
    await assertFails(getBytes(ref(asAnonymous(), path)));
    await assertFails(getBytes(ref(asMember(), path)));
    await assertFails(getBytes(ref(testEnv.authenticatedContext('android-only', { areas: ['windows-intern'] }).storage(), path)));
    await assertFails(getBytes(ref(testEnv.authenticatedContext('windows-other', { windowsAreas: ['fremd'] }).storage(), path)));
  });
  it('Freischaltung berechtigt weder zum Hochladen noch zum Löschen', async () => {
    await assertFails(uploadBytes(ref(member(), path), bytes));
    await assertFails(deleteObject(ref(member(), path)));
  });
  it('nicht bestätigte Uploads und leere Zuordnungen bleiben gesperrt', async () => {
    for (const [name, metadata] of [['pending.zip', { windowsAreaId: 'windows-intern', windowsCatalogReady: 'false' }], ['unassigned.zip', { windowsAreaId: '', windowsCatalogReady: 'true' }]]) {
      await testEnv.withSecurityRulesDisabled(context => uploadBytes(ref(context.storage(), 'windows/' + name), bytes, { customMetadata: metadata }));
      await assertFails(getBytes(ref(member(), 'windows/' + name)));
    }
  });
});

describe("Nicht angemeldet", () => {
  it("darf nicht lesen", async () => {
    await assertFails(getBytes(ref(asAnonymous(), "apks/vorhanden.apk")));
  });

  it("darf nicht hochladen", async () => {
    await assertFails(uploadBytes(ref(asAnonymous(), "apks/x.apk"), bytes));
  });
});

describe("Bereich mit eingeschränktem Zugang im Storage", () => {
  it("freigeschaltetes Konto darf die Datei lesen", async () => {
    await assertSucceeds(getBytes(ref(asMember(), "restricted/interner-bereich/intern.apk")));
  });

  it("Konto ohne Freischaltung darf sie NICHT lesen", async () => {
    await assertFails(getBytes(ref(asUser(), "restricted/interner-bereich/intern.apk")));
  });

  it("Freischaltung für einen anderen Bereich genügt NICHT", async () => {
    await assertFails(getBytes(ref(asOtherMember(), "restricted/interner-bereich/intern.apk")));
  });

  it("Admin darf lesen und ablegen", async () => {
    await assertSucceeds(getBytes(ref(asAdmin(), "restricted/interner-bereich/intern.apk")));
    await assertSucceeds(
      uploadBytes(ref(asAdmin(), "restricted/interner-bereich/neu.apk"), bytes, {
        customMetadata: { ownerUid: ADMIN_UID },
      })
    );
  });

  it("freigeschaltetes Konto darf NICHT ablegen", async () => {
    await assertFails(
      uploadBytes(ref(asMember(), "restricted/interner-bereich/eigen.apk"), bytes)
    );
  });

  it("Nicht angemeldet darf nicht lesen", async () => {
    await assertFails(getBytes(ref(asAnonymous(), "restricted/interner-bereich/intern.apk")));
  });
});

for (const folder of ["apks", "icons", "screenshots", "windows", "web-app-icons", "restricted/interner-bereich"]) {
  it(folder + ": anderer Admin darf Dateien ersetzen und löschen", async () => {
    const path = folder + "/gemeinsam.bin";
    await assertSucceeds(uploadBytes(ref(asAdmin(), path), bytes, { customMetadata: { ownerUid: ADMIN_UID } }));
    const secondAdmin = testEnv.authenticatedContext("admin2-uid", { admin: true }).storage();
    await assertSucceeds(uploadBytes(ref(secondAdmin, path), bytes, { customMetadata: { ownerUid: ADMIN_UID } }));
    await assertFails(deleteObject(ref(asUser(), path)));
    await assertSucceeds(deleteObject(ref(secondAdmin, path)));
  });
}
