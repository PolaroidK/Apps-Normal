/**
 * Anbindung an den Import-Endpunkt und das Speichern des geprüften Rezepts.
 *
 * Wichtig: Der Endpunkt erkennt nur, er schreibt nicht. Geschrieben wird hier –
 * erst nachdem ein Mensch das Ergebnis im Formular geprüft hat.
 */

import {
  deleteDoc,
  doc,
  runTransaction,
  collection,
  getDocs,
  limit,
  orderBy,
  query,
} from 'firebase/firestore';
import { deleteObject, getDownloadURL, ref, uploadBytes } from 'firebase/storage';
import { auth, db, storage } from './firebase.ts';
import {
  flacheZutaten,
  pruefeRezept,
  type ErkanntesRezept,
  type Pruefergebnis,
  type SchrittZutaten,
} from '../../shared/rezept-schema.ts';

const WORKER = 'https://bella-cucina-import.benjamin-alexander-klewer.workers.dev';
const ENDPUNKT = `${WORKER}/import`;
const ZUORDNUNGS_ENDPUNKT = `${WORKER}/zuordnung`;

export interface Verbrauch {
  eingabeTokens: number;
  ausgabeTokens: number;
}

export interface Bildvorschlag {
  /** Base64 ohne Data-URL-Präfix. */
  daten: string;
  medientyp: string;
  herkunft: string;
}

export interface Importergebnis {
  rezept: ErkanntesRezept;
  pruefung: Pruefergebnis;
  verbrauch: Verbrauch;
  /** Beim URL-Import mitgeladenes Bild der Seite. */
  bildvorschlag?: Bildvorschlag;
  quellenhinweis?: string;
}

/** Wandelt einen Bildvorschlag in eine Datei, die nach Storage geladen werden kann. */
export function alsDatei(vorschlag: Bildvorschlag): File {
  const roh = atob(vorschlag.daten);
  const bytes = new Uint8Array(roh.length);
  for (let i = 0; i < roh.length; i++) bytes[i] = roh.charCodeAt(i);
  const endung = vorschlag.medientyp.split('/')[1]?.split('+')[0] || 'jpg';
  return new File([bytes], `rezeptbild.${endung}`, { type: vorschlag.medientyp });
}

/** Liest eine Datei als Base64 ohne das `data:`-Präfix. */
function alsBase64(datei: File): Promise<string> {
  return new Promise((erfuellen, ablehnen) => {
    const leser = new FileReader();
    leser.onload = () => {
      const ergebnis = String(leser.result);
      const komma = ergebnis.indexOf(',');
      erfuellen(komma >= 0 ? ergebnis.slice(komma + 1) : ergebnis);
    };
    leser.onerror = () => ablehnen(new Error('Die Datei konnte nicht gelesen werden.'));
    leser.readAsDataURL(datei);
  });
}

export type Quellenart =
  | { typ: 'pdf' | 'bild'; datei: File }
  | { typ: 'text' | 'url'; inhalt: string };

/**
 * Schickt eine Vorlage an den Endpunkt.
 *
 * `bekannteKategorien` sind die im Bestand vorhandenen Kategorien in ihrer echten
 * Schreibweise – damit folgt die Erkennung der gelebten Schreibweise statt einer
 * festen Liste. Siehe project/bella-cucina/docs/DATENFORMAT.md.
 */
export async function erkenneRezept(
  quelle: Quellenart,
  bekannteKategorien: string[],
): Promise<Importergebnis> {
  const nutzer = auth.currentUser;
  if (!nutzer) throw new Error('Nicht angemeldet.');

  const koerper: Record<string, unknown> = { bekannteKategorien, typ: quelle.typ };
  // Über das Vorhandensein von `datei` unterscheiden: das grenzt die Union
  // zuverlässiger ein als ein Vergleich mehrerer typ-Werte.
  if ('datei' in quelle) {
    koerper.inhalt = await alsBase64(quelle.datei);
    if (quelle.typ === 'bild') koerper.medientyp = quelle.datei.type || 'image/jpeg';
  } else {
    koerper.inhalt = quelle.inhalt;
  }

  const antwort = await fetch(ENDPUNKT, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${await nutzer.getIdToken()}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(koerper),
  });

  if (!antwort.ok) {
    const daten = (await antwort.json().catch(() => ({}))) as { fehler?: string };
    throw new Error(daten.fehler ?? `Der Endpunkt antwortete mit ${antwort.status}.`);
  }

  return (await antwort.json()) as Importergebnis;
}

/**
 * Lässt die Zutaten eines vorhandenen Rezepts seinen Schritten neu zuordnen.
 *
 * Der schmale Bruder von [erkenneRezept]: hinein gehen nur Zutatenliste und
 * Schritte, heraus kommt ausschließlich die Zuordnung. Kein Bild, kein Rezepttext –
 * deshalb kostet der Aufruf einen Bruchteil eines vollen Imports.
 *
 * Gedacht für den Bestand: dort stehen Zutaten in Schritten, in denen sie nicht
 * gebraucht werden. Ob eine Wiederholung falsch ist (dieselben 4 Eier) oder richtig
 * (zweimal Öl zum Anbraten), lässt sich nicht regelbasiert entscheiden.
 *
 * **Ein Aufruf je Rezept, auf ausdrückliche Handlung.** Nie in Schleifen – siehe
 * agent-rules.json, Web-Regeln.
 */
export async function ordneZutatenZu(rezept: {
  name: string;
  zutaten: string[];
  zubereitung: string[];
}): Promise<{ zubereitungZutaten: SchrittZutaten[]; verbrauch: Verbrauch }> {
  const nutzer = auth.currentUser;
  if (!nutzer) throw new Error('Nicht angemeldet.');

  const antwort = await fetch(ZUORDNUNGS_ENDPUNKT, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${await nutzer.getIdToken()}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      name: rezept.name,
      zutaten: rezept.zutaten,
      zubereitung: rezept.zubereitung,
    }),
  });

  if (!antwort.ok) {
    const daten = (await antwort.json().catch(() => ({}))) as { fehler?: string };
    throw new Error(daten.fehler ?? `Der Endpunkt antwortete mit ${antwort.status}.`);
  }
  return (await antwort.json()) as { zubereitungZutaten: SchrittZutaten[]; verbrauch: Verbrauch };
}

/**
 * Speichert ein geprüftes Rezept und gibt die vergebene ID zurück.
 *
 * Die ID entsteht als `max(id) + 1` in einer Transaktion. Sie wird bewusst nicht
 * von der Erkennung geliefert: zwei gleichzeitige Importe würden sonst dieselbe
 * Nummer vergeben.
 */
export async function speichereRezept(rezept: ErkanntesRezept, bild?: File): Promise<number> {
  // Die höchste ID wird vor der Transaktion gelesen: Firestore erlaubt in einer
  // Transaktion keine Abfragen im Web-SDK, nur Einzeldokumente. Der Schreibvorgang
  // prüft danach, dass die Nummer wirklich frei ist.
  const bisher = await getDocs(query(collection(db, 'rezepte'), orderBy('id', 'desc'), limit(1)));
  const hoechste = (bisher.docs[0]?.data()?.id as number | undefined) ?? 0;

  const daten: Record<string, unknown> = {
    ...rezept,
    zutaten: flacheZutaten(rezept.zutatenGruppiert),
  };

  const id = await runTransaction(db, async (transaktion) => {
    for (let kandidat = hoechste + 1; kandidat <= hoechste + 20; kandidat++) {
      const verweis = doc(db, 'rezepte', String(kandidat));
      const vorhanden = await transaktion.get(verweis);
      if (vorhanden.exists()) continue;
      transaktion.set(verweis, { ...daten, id: kandidat });
      return kandidat;
    }
    throw new Error('Es konnte keine freie Rezept-ID gefunden werden.');
  });

  if (bild) {
    // Das Bild wird nach dem Rezept hochgeladen, weil der Dateiname die ID
    // enthält. Ein Fehlschlag hier lässt das Rezept ohne Bild zurück – besser als
    // ein verwaistes Bild ohne Rezept.
    const endung = bild.name.split('.').pop()?.toLowerCase() || 'jpg';
    const ziel = ref(storage, `rezept_bilder/rezept_${id}_${Date.now()}.${endung}`);
    await uploadBytes(ziel, bild, { contentType: bild.type || 'image/jpeg' });
    const adresse = await getDownloadURL(ziel);
    await runTransaction(db, async (transaktion) => {
      const verweis = doc(db, 'rezepte', String(id));
      transaktion.update(verweis, { imageUrl: adresse });
    });
  }

  return id;
}

/**
 * Überschreibt ein bestehendes Rezept.
 *
 * Die `id` bleibt unverändert – sie ist die fachliche Kennung, auf die Favoriten
 * verweisen. Ein neues Bild wird zusätzlich nach
 * Storage geladen; ohne neues Bild bleibt `imageUrl` unangetastet.
 */
export async function aktualisiereRezept(
  id: number,
  rezept: ErkanntesRezept,
  bild?: File,
): Promise<void> {
  const daten: Record<string, unknown> = {
    ...rezept,
    id,
    zutaten: flacheZutaten(rezept.zutatenGruppiert),
  };

  if (bild) {
    const endung = bild.name.split('.').pop()?.toLowerCase() || 'jpg';
    const ziel = ref(storage, `rezept_bilder/rezept_${id}_${Date.now()}.${endung}`);
    await uploadBytes(ziel, bild, { contentType: bild.type || 'image/jpeg' });
    daten.imageUrl = await getDownloadURL(ziel);
  }

  const verweis = doc(db, 'rezepte', String(id));
  await runTransaction(db, async (transaktion) => {
    const vorhanden = await transaktion.get(verweis);
    if (!vorhanden.exists()) {
      throw new Error(`Rezept ${id} existiert nicht mehr – vielleicht zwischenzeitlich gelöscht.`);
    }
    transaktion.update(verweis, daten);
  });
}

/**
 * Löscht ein Rezept samt Bild.
 *
 * Reihenfolge mit Absicht: erst das Dokument, dann das Bild. Bleibt das Bild
 * liegen, ist das nur belegter Speicher; ein Bild ohne Rezept wäre schlimmer.
 *
 * Bilder des Altbestands liegen unter storage.googleapis.com-Adressen und wurden
 * nicht über das SDK hochgeladen – die lassen sich hier nicht entfernen. Das ist
 * kein Fehlerfall und bricht das Löschen nicht ab.
 */
export async function loescheRezept(id: number, imageUrl?: string): Promise<void> {
  await deleteDoc(doc(db, 'rezepte', String(id)));

  if (imageUrl?.includes('firebasestorage.googleapis.com')) {
    try {
      await deleteObject(ref(storage, imageUrl));
    } catch {
      // Ein nicht gelöschtes Bild ist hinnehmbar; das Rezept ist weg.
    }
  }
}

/** Erneute Prüfung im Browser, nachdem im Formular korrigiert wurde. */
export function pruefeErneut(rezept: ErkanntesRezept): Pruefergebnis {
  return pruefeRezept(rezept);
}
