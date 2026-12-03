import 'fake-indexeddb/auto';
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { bildDownloadAdresse, leseLokaleRezepte, leseLokalesBild, speichereServerstand } from '../../../src/lokaler-bestand.ts';
import type { Rezept } from '../../../src/rezepte.ts';

const rezept: Rezept = { id: 42, name: 'Suppe', kategorien: ['Suppen'], portionen: 4, zeit: '20 Min', schwierigkeit: 'Einfach', zutaten: ['½ Bund Petersilie', '2 × 400 g Tomaten'], zutatenGruppiert: [{ gruppe: 'Gemüse', zutaten: ['½ Bund Petersilie', '2 × 400 g Tomaten'] }], zubereitung: ['20 Minuten kochen'], zubereitungZutaten: [['2 × 400 g Tomaten']], tipps: '', imageUrl: 'https://example.com/bild.jpg' };

describe('Lokaler Rezeptbestand', () => {
  it('nutzt für öffentliche Bestandsbilder den browserlesbaren Download-Endpunkt', () => {
    assert.equal(bildDownloadAdresse('https://storage.googleapis.com/rezeptapp-37253.firebasestorage.app/rezept_bilder/rezept_42_hash.webp'),
      'https://storage.googleapis.com/download/storage/v1/b/rezeptapp-37253.firebasestorage.app/o/rezept_bilder%2Frezept_42_hash.webp?alt=media');
  });

  it('speichert, aktualisiert und entfernt Rezepte und zugehörige Bild-BLOBs atomar', async () => {
    await speichereServerstand([rezept]);
    assert.deepEqual(await leseLokaleRezepte(), [rezept]);
    const db = await new Promise<IDBDatabase>((resolve) => { const r = indexedDB.open('bella-cucina-rezepte'); r.onsuccess = () => resolve(r.result); });
    await new Promise<void>((resolve) => { const tx = db.transaction('bilder', 'readwrite'); tx.objectStore('bilder').put({ id: 42, daten: new Blob(['bild']) }); tx.oncomplete = () => resolve(); });
    assert.equal(await (await leseLokalesBild(42))?.text(), 'bild');
    await speichereServerstand([{ ...rezept, portionen: 6 }]);
    assert.equal((await leseLokaleRezepte())[0].portionen, 6);
    assert.notEqual(await leseLokalesBild(42), undefined);
    await assert.rejects(speichereServerstand([rezept, rezept]));
    assert.equal((await leseLokaleRezepte())[0].portionen, 6);
    await speichereServerstand([]);
    assert.deepEqual(await leseLokaleRezepte(), []);
    assert.equal(await leseLokalesBild(42), undefined);
    db.close();
  });
});
