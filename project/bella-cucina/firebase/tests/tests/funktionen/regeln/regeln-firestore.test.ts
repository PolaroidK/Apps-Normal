/**
 * Prüft die Firestore-Regeln gegen den Emulator.
 *
 * Anlass: Die Regeln lagen lange nur in der Firebase Console und liessen sich nicht
 * nachvollziehen. Einmal waren es abgelaufene Testregeln, die monatelang jeden
 * Zugriff über das SDK abgelehnt haben, ohne dass es auffiel – die Bilder blieben
 * sichtbar, weil sie einzeln öffentlich freigegeben waren.
 *
 * Diese Tests prüfen deshalb nicht nur, was erlaubt sein soll, sondern vor allem,
 * was **verboten** bleiben muss. Sie laufen ohne Zugriff auf das echte Projekt.
 *
 * Ausführen:
 *   cd firebase/tests && npm run test:changed
 */

import { readFileSync } from 'node:fs';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
  type RulesTestEnvironment,
} from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, deleteDoc, collection, getDocs, writeBatch, Timestamp, runTransaction } from 'firebase/firestore';
import { after, before, beforeEach, describe, it } from 'node:test';

const hier = dirname(fileURLToPath(import.meta.url));

/** Die uid, die in den Regeln als Importeur eingetragen ist. */
const IMPORTEUR = 'OHKvBQmTHxaUBImcnjbOZCUbL172';
/** Ein zweites Konto im selben Haushalt – etwa ein Familienmitglied. */
const PARTNER = 'zweiteskonto000000000000000';
/** Ein Konto, das mit dem Haushalt nichts zu tun hat. */
const FREMDER = 'fremdeskonto00000000000000x';

let umgebung: RulesTestEnvironment;

before(async () => {
  umgebung = await initializeTestEnvironment({
    projectId: 'bella-cucina-regeltest',
    firestore: {
      rules: readFileSync(resolve(hier, '../../../../firestore.rules'), 'utf8'),
      host: '127.0.0.1',
      port: 8080,
    },
  });
});

after(async () => umgebung.cleanup());

beforeEach(async () => {
  await umgebung.clearFirestore();
  // Ausgangslage ohne Regelprüfung herstellen: der Partner gehört zum Haushalt des
  // Importeurs, so wie es verbindeHaushalt() einträgt.
  await umgebung.withSecurityRulesDisabled(async (zugang) => {
    const db = zugang.firestore();
    await setDoc(doc(db, 'users', IMPORTEUR), { email: 'alex@example.de', name: 'Alex' });
    await setDoc(doc(db, 'users', PARTNER), { name: 'Partner', haushaltId: IMPORTEUR });
    await setDoc(doc(db, 'users', FREMDER), { name: 'Fremder' });
    await setDoc(doc(db, 'rezepte', '1'), { id: 1, name: 'Käsekuchen' });
    await setDoc(doc(db, 'haushalte', IMPORTEUR, 'einkaufsliste', '1_mehl_g'), {
      name: 'Mehl',
      menge: '500',
      einheit: 'g',
      erledigt: false,
      rezeptId: 1,
    });
  });
});

describe('Rezepte', () => {
  it('eigene Kategorien sind öffentlich lesbar, aber nicht öffentlich schreibbar', async () => {
    const db = umgebung.unauthenticatedContext().firestore();
    await assertSucceeds(getDoc(doc(db, 'kategorien', 'eigene')));
    await assertFails(setDoc(doc(db, 'kategorien', 'eigene'), { namen: ['Fremd'] }));
  });
  it('jedes angemeldete Konto darf lesen', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertSucceeds(getDoc(doc(db, 'rezepte', '1')));
  });

  it('Rezepte sind auch ohne Anmeldung lesbar', async () => {
    const db = umgebung.unauthenticatedContext().firestore();
    await assertSucceeds(getDoc(doc(db, 'rezepte', '1')));
  });

  it('nur der eingetragene Importeur darf schreiben', async () => {
    const alex = umgebung.authenticatedContext(IMPORTEUR).firestore();
    await assertSucceeds(setDoc(doc(alex, 'rezepte', '2'), { id: 2, name: 'Neu' }));
  });

  it('ein anderes Konto darf keine Rezepte anlegen oder ändern', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertFails(setDoc(doc(db, 'rezepte', '2'), { id: 2, name: 'Untergeschoben' }));
    await assertFails(setDoc(doc(db, 'rezepte', '1'), { id: 1, name: 'Verändert' }));
  });

  it('ein anderes Konto darf keine Rezepte löschen', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertFails(deleteDoc(doc(db, 'rezepte', '1')));
  });
});

describe('Nutzerdaten', () => {
  it('das eigene Kontodokument ist les- und schreibbar', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertSucceeds(getDoc(doc(db, 'users', PARTNER)));
    await assertSucceeds(setDoc(doc(db, 'users', PARTNER), { name: 'Neuer Name' }, { merge: true }));
  });

  it('fremde Kontodokumente bleiben verschlossen', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertFails(getDoc(doc(db, 'users', IMPORTEUR)));
    await assertFails(setDoc(doc(db, 'users', IMPORTEUR), { haushaltId: 'gekapert' }));
  });

  it('die eigenen Favoriten und die eigene Liste sind zugänglich', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertSucceeds(
      setDoc(doc(db, 'users', PARTNER, 'bellaCucina', 'personalData'), {
        favoriten: [{ rezeptId: 1 }],
        einkaufsliste: [],
      }),
    );
    await assertSucceeds(getDoc(doc(db, 'users', PARTNER, 'bellaCucina', 'personalData')));
  });

  it('fremde Favoriten bleiben verschlossen', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(getDoc(doc(db, 'users', PARTNER, 'bellaCucina', 'personalData')));
  });
});

describe('Gemeinsame Einkaufsliste', () => {
  it('wer den Haushalt angelegt hat, kommt an die Liste', async () => {
    const db = umgebung.authenticatedContext(IMPORTEUR).firestore();
    await assertSucceeds(getDocs(collection(db, 'haushalte', IMPORTEUR, 'einkaufsliste')));
  });

  /**
   * Der eigentliche Zweck der Funktion: ein zweites Konto tritt über den Sync-Code
   * bei und arbeitet an derselben Liste. Sein Kontodokument trägt dann
   * `haushaltId = <uid des Einladenden>` – genau das setzt `verbindeHaushalt()`.
   */
  it('wer dem Haushalt beigetreten ist, kommt ebenfalls an die Liste', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertSucceeds(getDocs(collection(db, 'haushalte', IMPORTEUR, 'einkaufsliste')));
    await assertSucceeds(
      setDoc(doc(db, 'haushalte', IMPORTEUR, 'einkaufsliste', '-1_butter_'), {
        name: 'Butter',
        menge: '',
        einheit: '',
        erledigt: false,
        rezeptId: -1,
      }),
    );
  });

  it('ein Konto ohne Haushaltszuordnung bleibt draußen', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(getDocs(collection(db, 'haushalte', IMPORTEUR, 'einkaufsliste')));
    await assertFails(
      setDoc(doc(db, 'haushalte', IMPORTEUR, 'einkaufsliste', 'x'), { name: 'Fremd' }),
    );
  });

  it('die eigene, nicht geteilte Liste ist zugänglich', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertSucceeds(
      setDoc(doc(db, 'users', FREMDER, 'einkaufsliste', '-1_salz_'), { name: 'Salz' }),
    );
  });
});

describe('Sync-Codes', () => {
  beforeEach(async () => {
    await umgebung.withSecurityRulesDisabled(async (zugang) => {
      await setDoc(doc(zugang.firestore(), 'sync_codes', '123456'), {
        code: '123456',
        haushaltId: IMPORTEUR,
        createdBy: IMPORTEUR,
      });
    });
  });

  it('ein bekannter Code lässt sich abrufen – das ist der Beitritt', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertSucceeds(getDoc(doc(db, 'sync_codes', '123456')));
  });

  it('ein Code lässt sich anlegen und nach dem Beitritt löschen', async () => {
    const db = umgebung.authenticatedContext(IMPORTEUR).firestore();
    await assertSucceeds(
      setDoc(doc(db, 'sync_codes', '654321'), {
        code: '654321',
        haushaltId: IMPORTEUR,
        createdBy: IMPORTEUR,
      }),
    );
    await assertSucceeds(deleteDoc(doc(db, 'sync_codes', '654321')));
  });

  /**
   * Der gefährlichste Fall. Ohne die Prüfung beim Anlegen könnte sich jedes
   * angemeldete Konto selbst eine Einladung in einen **fremden** Haushalt
   * ausstellen: Code mit fremder haushaltId anlegen, selbst einlösen, fertig.
   * Der Beitritt selbst ist ja erlaubt – die Sperre muss davor greifen.
   */
  it('niemand darf einen Code auf einen fremden Haushalt ausstellen', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(
      setDoc(doc(db, 'sync_codes', '111111'), {
        code: '111111',
        haushaltId: IMPORTEUR,
        createdBy: FREMDER,
      }),
    );
  });

  it('auch nicht mit fremder Absenderangabe', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(
      setDoc(doc(db, 'sync_codes', '222222'), {
        code: '222222',
        haushaltId: IMPORTEUR,
        createdBy: IMPORTEUR,
      }),
    );
  });

  it('ein Code auf den eigenen Haushalt ist erlaubt', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertSucceeds(
      setDoc(doc(db, 'sync_codes', '333333'), {
        code: '333333',
        haushaltId: FREMDER,
        createdBy: FREMDER,
      }),
    );
  });

  it('wer schon in einem Haushalt ist, darf dafür einladen', async () => {
    // Der Partner gehört zum Haushalt des Importeurs und lädt eine dritte Person ein.
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertSucceeds(
      setDoc(doc(db, 'sync_codes', '444444'), {
        code: '444444',
        haushaltId: IMPORTEUR,
        createdBy: PARTNER,
      }),
    );
  });

  it('ein bestehender Code lässt sich nicht umschreiben', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(
      setDoc(doc(db, 'sync_codes', '123456'), { haushaltId: FREMDER }, { merge: true }),
    );
  });

  /**
   * Ohne diese Sperre könnte jedes angemeldete Konto alle offenen Codes auflisten
   * und sich in einen beliebigen fremden Haushalt einladen. Ein Code ist zum
   * Abtippen gedacht: wer ihn hat, darf ihn einlösen – wer ihn nicht hat, soll ihn
   * nicht finden können.
   */
  it('die Codes lassen sich nicht auflisten', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(getDocs(collection(db, 'sync_codes')));
  });

  it('ohne Anmeldung geht gar nichts', async () => {
    const db = umgebung.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(db, 'sync_codes', '123456')));
  });
});

describe('Eigene Kategorien', () => {
  it('jedes angemeldete Konto darf lesen', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertSucceeds(getDoc(doc(db, 'kategorien', 'eigene')));
  });

  it('nur der Importeur darf schreiben', async () => {
    const alex = umgebung.authenticatedContext(IMPORTEUR).firestore();
    await assertSucceeds(setDoc(doc(alex, 'kategorien', 'eigene'), { namen: ['Neu'] }));

    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertFails(setDoc(doc(db, 'kategorien', 'eigene'), { namen: ['Verboten'] }));
  });
});

describe('Rezeptvorschläge', () => {
  it('eigenen offenen Vorschlag anlegen ist erlaubt', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertSucceeds(
      setDoc(doc(db, 'vorschlaege', 'v1'), {
        name: 'Vorschlag',
        adresse: 'http://...',
        notiz: '...',
        vorgeschlagenVon: PARTNER,
        vorgeschlagenVonName: 'Partner',
        status: 'offen',
        erstelltAm: new Date(),
      }),
    );
  });

  it('Vorschlag unter fremder uid ist verboten', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertFails(
      setDoc(doc(db, 'vorschlaege', 'v2'), {
        name: 'Gekapert',
        vorgeschlagenVon: FREMDER,
        status: 'offen',
      }),
    );
  });

  it('Vorschlag mit Status ungleich offen beim Anlegen verboten', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    await assertFails(
      setDoc(doc(db, 'vorschlaege', 'v3'), {
        name: 'Direkt erledigt',
        vorgeschlagenVon: PARTNER,
        status: 'erledigt',
      }),
    );
  });

  it('Importeur darf alles lesen und Status ändern', async () => {
    await umgebung.withSecurityRulesDisabled(async (zugang) => {
      await setDoc(doc(zugang.firestore(), 'vorschlaege', 'v4'), {
        name: 'Vorschlag von Partner',
        vorgeschlagenVon: PARTNER,
        status: 'offen',
      });
    });

    const alex = umgebung.authenticatedContext(IMPORTEUR).firestore();
    await assertSucceeds(getDoc(doc(alex, 'vorschlaege', 'v4')));
    await assertSucceeds(
      setDoc(doc(alex, 'vorschlaege', 'v4'), { status: 'erledigt' }, { merge: true }),
    );
  });

  it('fremdes Konto darf fremden Vorschlag nicht lesen oder ändern', async () => {
    await umgebung.withSecurityRulesDisabled(async (zugang) => {
      await setDoc(doc(zugang.firestore(), 'vorschlaege', 'v4'), {
        name: 'Vorschlag von Partner',
        vorgeschlagenVon: PARTNER,
        status: 'offen',
      });
    });

    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(getDoc(doc(db, 'vorschlaege', 'v4')));
    await assertFails(setDoc(doc(db, 'vorschlaege', 'v4'), { status: 'erledigt' }, { merge: true }));
  });

  it('Ersteller darf eigenen offenen Vorschlag löschen, Dritter nicht', async () => {
    await umgebung.withSecurityRulesDisabled(async (zugang) => {
      await setDoc(doc(zugang.firestore(), 'vorschlaege', 'v5'), {
        name: 'Vom Partner',
        vorgeschlagenVon: PARTNER,
        status: 'offen',
      });
    });

    const fremd = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(deleteDoc(doc(fremd, 'vorschlaege', 'v5')));

    const partner = umgebung.authenticatedContext(PARTNER).firestore();
    await assertSucceeds(deleteDoc(doc(partner, 'vorschlaege', 'v5')));
  });

  it('Ersteller darf bearbeiteten Vorschlag nicht mehr löschen', async () => {
    await umgebung.withSecurityRulesDisabled(async (zugang) => {
      await setDoc(doc(zugang.firestore(), 'vorschlaege', 'v6'), {
        name: 'Vom Partner',
        vorgeschlagenVon: PARTNER,
        status: 'erledigt',
      });
    });

    const partner = umgebung.authenticatedContext(PARTNER).firestore();
    await assertFails(deleteDoc(doc(partner, 'vorschlaege', 'v6')));
  });
});

describe('Alles Übrige', () => {
  it('unbekannte Sammlungen sind gesperrt', async () => {
    const db = umgebung.authenticatedContext(IMPORTEUR).firestore();
    await assertFails(getDoc(doc(db, 'irgendwas', 'x')));
    await assertFails(setDoc(doc(db, 'irgendwas', 'x'), { a: 1 }));
  });
});

describe('Gemeinsame Favoriten und sicherer Beitritt', () => {
  it('Partner teilen Favoriten, fremde und unangemeldete Konten nicht', async () => {
    const owner = umgebung.authenticatedContext(IMPORTEUR).firestore();
    const partner = umgebung.authenticatedContext(PARTNER).firestore();
    const fremder = umgebung.authenticatedContext(FREMDER).firestore();
    const pfad = ['haushalte', IMPORTEUR, 'bellaCucina', 'favoriten'] as const;
    await assertSucceeds(setDoc(doc(owner, ...pfad), { favoriten: [{ rezeptId: 1 }] }));
    await assertSucceeds(getDoc(doc(partner, ...pfad)));
    await assertSucceeds(setDoc(doc(partner, ...pfad), { favoriten: [] }));
    await assertFails(getDoc(doc(fremder, ...pfad)));
    await assertFails(getDoc(doc(umgebung.unauthenticatedContext().firestore(), ...pfad)));
  });

  it('eigenes Profil erlaubt keine selbst erteilten fremden Haushaltsrechte', async () => {
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    await assertFails(setDoc(doc(db, 'users', FREMDER), { haushaltId: IMPORTEUR }, { merge: true }));
  });

  it('gültiger Code muss beim Beitritt atomar verbraucht werden', async () => {
    await umgebung.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'sync_codes', '654321'), {
        haushaltId: IMPORTEUR, createdBy: IMPORTEUR, createdAt: Timestamp.now(),
      });
    });
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    const profil = { haushaltId: IMPORTEUR, haushaltCode: '654321' };
    await assertFails(setDoc(doc(db, 'users', FREMDER), profil, { merge: true }));
    const batch = writeBatch(db);
    batch.set(doc(db, 'users', FREMDER), profil, { merge: true });
    batch.delete(doc(db, 'sync_codes', '654321'));
    await assertSucceeds(batch.commit());
    await assertSucceeds(getDoc(doc(db, 'haushalte', IMPORTEUR, 'bellaCucina', 'favoriten')));
  });

  it('abgelaufene Codes erlauben keinen Beitritt', async () => {
    await umgebung.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), 'sync_codes', '654321'), {
        haushaltId: IMPORTEUR, createdBy: IMPORTEUR,
        createdAt: Timestamp.fromMillis(Date.now() - 16 * 60 * 1000),
      });
    });
    const db = umgebung.authenticatedContext(FREMDER).firestore();
    const batch = writeBatch(db);
    batch.set(doc(db, 'users', FREMDER), { haushaltId: IMPORTEUR, haushaltCode: '654321' }, { merge: true });
    batch.delete(doc(db, 'sync_codes', '654321'));
    await assertFails(batch.commit());
  });

  it('Merge von Favoriten erhält historische Einkaufsfelder', async () => {
    const db = umgebung.authenticatedContext(PARTNER).firestore();
    const ref = doc(db, 'users', PARTNER, 'bellaCucina', 'personalData');
    await setDoc(ref, { einkaufsliste: [{ name: 'Mehl' }], favoriten: [] });
    await setDoc(ref, { favoriten: [{ rezeptId: 1 }] }, { merge: true });
    const daten = (await getDoc(ref)).data();
    if (JSON.stringify(daten?.einkaufsliste) !== JSON.stringify([{ name: 'Mehl' }])) throw new Error('Altbestand verändert');
  });
});
