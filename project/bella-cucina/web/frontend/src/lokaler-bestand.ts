import type { Rezept } from './rezepte.ts';

interface Bild { id: number; quelle: string; stand: string; daten: Blob }
let verbindung: Promise<IDBDatabase> | undefined;
function oeffnen(): Promise<IDBDatabase> {
  return verbindung ??= new Promise((resolve, reject) => {
    const req = indexedDB.open('bella-cucina-rezepte', 1);
    req.onupgradeneeded = () => {
      req.result.createObjectStore('rezepte', { keyPath: 'id' });
      req.result.createObjectStore('bilder', { keyPath: 'id' });
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => { verbindung = undefined; reject(req.error); };
  });
}
function ergebnis<T>(req: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => { req.onsuccess = () => resolve(req.result); req.onerror = () => reject(req.error); });
}
function fertig(tx: IDBTransaction): Promise<void> {
  return new Promise((resolve, reject) => { tx.oncomplete = () => resolve(); tx.onabort = () => reject(tx.error); tx.onerror = () => reject(tx.error); });
}
export async function leseLokaleRezepte(): Promise<Rezept[]> {
  const rezepte: Rezept[] = await ergebnis((await oeffnen()).transaction('rezepte').objectStore('rezepte').getAll());
  return rezepte.sort((a, b) => a.name.localeCompare(b.name, 'de'));
}
export async function speichereServerstand(rezepte: Rezept[]): Promise<void> {
  if (rezepte.some(r => r.id <= 0) || new Set(rezepte.map(r => r.id)).size !== rezepte.length) throw new Error('Ungültiger Rezeptbestand.');
  const db = await oeffnen();
  const tx = db.transaction(['rezepte', 'bilder'], 'readwrite');
  const ende = fertig(tx);
  tx.objectStore('rezepte').clear();
  rezepte.forEach(r => tx.objectStore('rezepte').put(r));
  const ids = new Set(rezepte.filter(r => r.imageUrl).map(r => r.id));
  const cursor = tx.objectStore('bilder').openCursor();
  cursor.onsuccess = () => { const c = cursor.result; if (c) { if (!ids.has(Number(c.key))) c.delete(); c.continue(); } };
  await ende;
}
export async function leseLokalesBild(id: number): Promise<Blob | undefined> {
  const bild: Bild | undefined = await ergebnis((await oeffnen()).transaction('bilder').objectStore('bilder').get(id));
  return bild?.daten;
}
/** Öffentliche Bestandsbilder über den CORS-fähigen JSON-Download-Endpunkt lesen. */
export function bildDownloadAdresse(quelle: string): string {
  const url = new URL(quelle);
  const praefix = '/rezeptapp-37253.firebasestorage.app/';
  if (url.protocol === 'https:' && url.hostname === 'storage.googleapis.com' && url.pathname.startsWith(praefix) && !url.search) {
    return 'https://storage.googleapis.com/download/storage/v1/b/rezeptapp-37253.firebasestorage.app/o/' + encodeURIComponent(decodeURIComponent(url.pathname.slice(praefix.length))) + '?alt=media';
  }
  return quelle;
}

/** Nur explizit per Schaltfläche: Browser können WLAN nicht zuverlässig feststellen. */
export async function ladeBilderLokal(signal: AbortSignal, fortschritt: (fertig: number, gesamt: number) => void): Promise<number> {
  const db = await oeffnen();
  const rezepte = await leseLokaleRezepte();
  let gespeichert = 0;
  for (const rezept of rezepte.filter(r => r.imageUrl)) {
    signal.throwIfAborted();
    const alt: Bild | undefined = await ergebnis(db.transaction('bilder').objectStore('bilder').get(rezept.id));
    const stand = JSON.stringify(rezept);
    if (alt?.stand !== stand) {
      const antwort = await fetch(bildDownloadAdresse(rezept.imageUrl!), { signal, credentials: 'omit' });
      if (!antwort.ok) throw new Error('Ein Rezeptbild konnte nicht geladen werden. Bitte später erneut versuchen.');
      const leser = antwort.body!.getReader();
      const teile: Uint8Array<ArrayBuffer>[] = [];
      let laenge = 0;
      try {
        while (true) {
          const { done, value } = await leser.read();
          if (done) break;
          laenge += value.byteLength;
          if (laenge > 12 * 1024 * 1024) throw new Error('Ein Rezeptbild ist zu groß.');
          teile.push(value as Uint8Array<ArrayBuffer>);
        }
      } finally { await leser.cancel(); }
      const bitmap = await createImageBitmap(new Blob(teile));
      let daten: Blob;
      try {
        const faktor = Math.min(1, 1200 / Math.max(bitmap.width, bitmap.height));
        const canvas = document.createElement('canvas');
        canvas.width = Math.max(1, Math.round(bitmap.width * faktor)); canvas.height = Math.max(1, Math.round(bitmap.height * faktor));
        canvas.getContext('2d')!.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
        daten = await new Promise<Blob>((resolve, reject) => canvas.toBlob(b => b ? resolve(b) : reject(new Error('Bild konnte nicht gespeichert werden.')), 'image/jpeg', .8));
        if (daten.size > 512 * 1024) throw new Error('Ein Rezeptbild ist zu groß.');
      } finally { bitmap.close(); }
      signal.throwIfAborted();
      const tx = db.transaction(['rezepte', 'bilder'], 'readwrite');
      const ende = fertig(tx);
      const aktuell = tx.objectStore('rezepte').get(rezept.id);
      aktuell.onsuccess = () => { if (JSON.stringify(aktuell.result) === stand) tx.objectStore('bilder').put({ id: rezept.id, quelle: rezept.imageUrl!, stand, daten } satisfies Bild); };
      await ende;
      window.dispatchEvent(new Event('bella-bilder'));
    }
    fortschritt(++gespeichert, rezepte.filter(r => r.imageUrl).length);
  }
  return gespeichert;
}
