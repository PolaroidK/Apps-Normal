/**
 * Prüft die Storage-Regeln gegen den Emulator.
 *
 * Anlass mit Vorgeschichte: Hier standen bis Juli 2026 Testregeln mit Ablaufdatum.
 * Sie sind am 13. Juni 2026 abgelaufen und haben seitdem jeden Zugriff über das SDK
 * abgelehnt – unbemerkt, weil die Bilder des Altbestands einzeln öffentlich
 * freigegeben sind und deshalb weiter angezeigt wurden. Aufgefallen wäre es erst
 * beim nächsten Bildupload.
 */

import { readFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
  type RulesTestEnvironment,
} from '@firebase/rules-unit-testing';
import { ref, uploadBytes, getBytes, deleteObject } from 'firebase/storage';
import { after, before, describe, it } from 'node:test';

const hier = dirname(fileURLToPath(import.meta.url));

const IMPORTEUR = 'OHKvBQmTHxaUBImcnjbOZCUbL172';
const ANDERES_KONTO = 'zweiteskonto000000000000000';

/** Ein winziges, gültiges JPEG-Kopfstück – der Inhalt ist für die Regeln unerheblich. */
const BILD = new Uint8Array([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46]);
const ALS_BILD = { contentType: 'image/jpeg' };

let umgebung: RulesTestEnvironment;

before(async () => {
  umgebung = await initializeTestEnvironment({
    projectId: 'bella-cucina-regeltest',
    storage: {
      rules: readFileSync(resolve(hier, '../../../../storage.rules'), 'utf8'),
      host: '127.0.0.1',
      port: 9199,
    },
  });
});

after(async () => umgebung.cleanup());

describe('Rezeptbilder', () => {
  it('der Importeur darf ein Bild hochladen', async () => {
    // Genau das tun App und WebApp nach dem Rezeptimport.
    const speicher = umgebung.authenticatedContext(IMPORTEUR).storage();
    await assertSucceeds(
      uploadBytes(ref(speicher, 'rezept_bilder/rezept_63_1753500000000.jpg'), BILD, ALS_BILD),
    );
  });

  it('ein anderes angemeldetes Konto darf lesen, aber nicht hochladen', async () => {
    const fremd = umgebung.authenticatedContext(ANDERES_KONTO).storage();
    await assertFails(
      uploadBytes(ref(fremd, 'rezept_bilder/untergeschoben.jpg'), BILD, ALS_BILD),
    );
  });

  it('ohne Anmeldung ist auch das Lesen über das SDK verboten', async () => {
    const anonym = umgebung.unauthenticatedContext().storage();
    await assertFails(getBytes(ref(anonym, 'rezept_bilder/rezept_63_1753500000000.jpg')));
  });

  it('der Importeur darf ein Bild löschen', async () => {
    // Beim Löschen eines Rezepts in der WebApp.
    const speicher = umgebung.authenticatedContext(IMPORTEUR).storage();
    await assertSucceeds(
      uploadBytes(ref(speicher, 'rezept_bilder/zu_loeschen.jpg'), BILD, ALS_BILD),
    );
    await assertSucceeds(deleteObject(ref(speicher, 'rezept_bilder/zu_loeschen.jpg')));
  });

  it('etwas, das kein Bild ist, wird abgelehnt', async () => {
    const speicher = umgebung.authenticatedContext(IMPORTEUR).storage();
    await assertFails(
      uploadBytes(ref(speicher, 'rezept_bilder/schaedlich.pdf'), BILD, {
        contentType: 'application/pdf',
      }),
    );
  });

  it('ein zu großes Bild wird abgelehnt', async () => {
    // Die Grenze liegt bei 5 MB. Die App verkleinert vorher auf 1568 Pixel, ein
    // unverkleinertes Kamerafoto käme darüber.
    const speicher = umgebung.authenticatedContext(IMPORTEUR).storage();
    const zuGross = new Uint8Array(6 * 1024 * 1024);
    zuGross.set(BILD);
    await assertFails(
      uploadBytes(ref(speicher, 'rezept_bilder/zu_gross.jpg'), zuGross, ALS_BILD),
    );
  });
});

describe('Alles außerhalb der Rezeptbilder', () => {
  it('ist auch für den Importeur gesperrt', async () => {
    const speicher = umgebung.authenticatedContext(IMPORTEUR).storage();
    await assertFails(uploadBytes(ref(speicher, 'irgendwo/datei.jpg'), BILD, ALS_BILD));
    await assertFails(getBytes(ref(speicher, 'irgendwo/datei.jpg')));
  });

  it('auch nicht in einem Unterordner der Rezeptbilder', async () => {
    // Die Regel greift nur für Dateien direkt unter rezept_bilder/.
    const speicher = umgebung.authenticatedContext(IMPORTEUR).storage();
    await assertFails(
      uploadBytes(ref(speicher, 'rezept_bilder/unterordner/datei.jpg'), BILD, ALS_BILD),
    );
  });
});
