/**
 * Lesender Zugriff auf die Rezeptsammlung.
 *
 * Das Feldformat entspricht project/bella-cucina/docs/DATENFORMAT.md. Beim Lesen gilt: ist
 * `zutatenGruppiert` vorhanden, hat es Vorrang vor `zutaten` – genauso wie in der
 * Android-App.
 */

import {
  arrayUnion,
  onSnapshot,
  collection,
  doc,
  getDoc,
  getDocs,
  limit,
  orderBy,
  query,
  setDoc,
} from 'firebase/firestore';
import { db } from './firebase.ts';
import { STANDARD_KATEGORIEN } from '../../shared/rezept-schema.ts';
import type { SchrittZutaten, Zutatengruppe } from '../../shared/rezept-schema.ts';
import { istImporteur } from './konto.ts';

export interface Rezept {
  id: number;
  name: string;
  kategorien: string[];
  portionen: number;
  zeit: string;
  schwierigkeit: string;
  zutaten: string[];
  zutatenGruppiert: Zutatengruppe[];
  zubereitung: string[];
  zubereitungZutaten: string[][];
  tipps: string;
  imageUrl?: string;
}

/** Liest die Schritt-Zutaten-Zuordnung, die im Bestand als Objektliste steht. */
function leseSchrittZutaten(rohwert: unknown, anzahlSchritte: number): string[][] {
  const liste = Array.isArray(rohwert) ? rohwert : [];
  const ergebnis = liste.map((eintrag) => {
    if (Array.isArray(eintrag)) return eintrag.filter((z): z is string => typeof z === 'string');
    const zutaten = (eintrag as SchrittZutaten | undefined)?.zutaten;
    return Array.isArray(zutaten) ? zutaten.filter((z): z is string => typeof z === 'string') : [];
  });
  // Auf die Schrittanzahl bringen – wie parseStepIngredients in der App.
  while (ergebnis.length < anzahlSchritte) ergebnis.push([]);
  return ergebnis.slice(0, anzahlSchritte);
}

function leseGruppen(rohwert: unknown): Zutatengruppe[] {
  if (!Array.isArray(rohwert)) return [];
  return rohwert
    .map((eintrag) => {
      const gruppe = eintrag as { gruppe?: unknown; zutaten?: unknown };
      return {
        gruppe: typeof gruppe.gruppe === 'string' ? gruppe.gruppe : '',
        zutaten: Array.isArray(gruppe.zutaten)
          ? gruppe.zutaten.filter((z): z is string => typeof z === 'string')
          : [],
      };
    })
    .filter((gruppe) => gruppe.zutaten.length > 0 || gruppe.gruppe !== '');
}

function leseRezept(felder: Record<string, unknown>): Rezept {
  const zubereitung = Array.isArray(felder.zubereitung)
    ? felder.zubereitung.filter((s): s is string => typeof s === 'string')
    : [];
  const gruppen = leseGruppen(felder.zutatenGruppiert);
  const flach = Array.isArray(felder.zutaten)
    ? felder.zutaten.filter((z): z is string => typeof z === 'string')
    : [];

  return {
    id: typeof felder.id === 'number' ? felder.id : 0,
    name: typeof felder.name === 'string' ? felder.name : 'Unbenannt',
    kategorien: Array.isArray(felder.kategorien)
      ? felder.kategorien.filter((k): k is string => typeof k === 'string')
      : [],
    portionen: typeof felder.portionen === 'number' ? felder.portionen : 1,
    zeit: typeof felder.zeit === 'string' ? felder.zeit : '',
    schwierigkeit: typeof felder.schwierigkeit === 'string' ? felder.schwierigkeit : '',
    // Gruppen haben Vorrang; die flache Liste ist der Rückfall.
    zutaten: gruppen.length ? gruppen.flatMap((g) => g.zutaten) : flach,
    zutatenGruppiert: gruppen,
    zubereitung,
    zubereitungZutaten: leseSchrittZutaten(felder.zubereitungZutaten, zubereitung.length),
    tipps: typeof felder.tipps === 'string' ? felder.tipps : '',
    imageUrl: typeof felder.imageUrl === 'string' ? felder.imageUrl : undefined,
  };
}

export async function ladeRezepte(): Promise<Rezept[]> {
  const schnappschuss = await getDocs(query(collection(db, 'rezepte'), orderBy('name')));
  return schnappschuss.docs
    .map((dokument) => leseRezept(dokument.data()))
    .filter((rezept) => rezept.id > 0);
}

/**
 * Liest die vom Nutzer angelegten Kategorien.
 *
 * Der Importeur liest sie aus Firestore (für alle sichtbar), andere Konten
 * nutzen nur den lokalen Speicher dieses Browsers. Beides wird zusammengeführt.
 */
export async function ladeEigeneKategorien(): Promise<string[]> {
  const lokal = JSON.parse(localStorage.getItem('bellaCucina.eigeneKategorien') || '[]');
  const eigene = Array.isArray(lokal) ? lokal.filter((k): k is string => typeof k === 'string') : [];

  try {
    const dok = await getDoc(doc(db, 'kategorien', 'eigene'));
    const namen = dok.data()?.namen;
    if (Array.isArray(namen)) {
      eigene.push(...namen.filter((k): k is string => typeof k === 'string'));
    }
  } catch {
    // Ohne Leserecht oder bei Offline-Betrieb bleibt es bei den lokalen.
  }

  return [...new Set(eigene)];
}

/**
 * Speichert eine neue Kategorie dauerhaft oder lokal.
 */
export async function speichereEigeneKategorie(name: string): Promise<void> {
  if (istImporteur()) {
    try {
      await setDoc(doc(db, 'kategorien', 'eigene'), { namen: arrayUnion(name) }, { merge: true });
    } catch (fehler) {
      console.warn('Firestore-Speichern fehlgeschlagen, weiche auf lokal aus:', fehler);
    }
  }

  // Immer auch lokal merken (als Cache für den Importeur, als einzige Ablage für andere).
  const aktuell = await ladeEigeneKategorien();
  if (!aktuell.some((k) => k.toLowerCase() === name.toLowerCase())) {
    const lokal = JSON.parse(localStorage.getItem('bellaCucina.eigeneKategorien') || '[]');
    localStorage.setItem('bellaCucina.eigeneKategorien', JSON.stringify([...lokal, name]));
  }
}

/**
 * Liefert die auswählbaren Kategorien in ihrer echten Schreibweise.
 *
 * Diese Liste geht als `bekannteKategorien` an den Import-Endpunkt, damit die
 * Erkennung der gelebten Schreibweise folgt statt einer festen Liste. Siehe
 * project/bella-cucina/docs/DATENFORMAT.md zu den Kurz- und Langformen.
 *
 * Der Bestand allein genügt nicht: eine neu eingeführte Kategorie hat noch kein
 * Rezept und wäre damit nicht auswählbar – das erste Rezept könnte sie nie
 * bekommen. Deshalb kommen die Standardwerte dazu. Umgekehrt bleiben im Bestand
 * vorhandene Schreibweisen erhalten, auch wenn sie nicht in der Standardliste
 * stehen.
 */
export async function ladeVorhandeneKategorien(): Promise<string[]> {
  const [rezepte, eigene] = await Promise.all([ladeRezepte(), ladeEigeneKategorien()]);
  const gesammelt = new Set([
    ...rezepte.flatMap((rezept) => rezept.kategorien),
    ...STANDARD_KATEGORIEN,
    ...eigene,
  ]);
  return [...gesammelt].sort((a, b) => a.localeCompare(b, 'de'));
}

/** Die höchste vergebene Rezept-ID – Grundlage für die nächste freie Nummer. */
export async function hoechsteRezeptId(): Promise<number> {
  const schnappschuss = await getDocs(
    query(collection(db, 'rezepte'), orderBy('id', 'desc'), limit(1)),
  );
  const erstes = schnappschuss.docs[0]?.data();
  return typeof erstes?.id === 'number' ? erstes.id : 0;
}

/**
 * Passende Mengenbezeichnung zur Kategorie.
 *
 * Bei Kuchen sind "12 Portionen" irreführend – erwartet werden Stücke, bei
 * Marmelade Gläser, bei Getränken ebenfalls Gläser.
 *
 * Bewusst abgeleitet statt als Feld gespeichert: ein zusätzliches Feld müsste in
 * App, WebApp, Importwerkzeug und Datenformat gepflegt werden und wäre im
 * Altbestand ohnehin leer.
 *
 * Dieselbe Zuordnung steht in `Mengenangabe.kt` der Android-App, dort mit eigenen
 * Symbolen statt Wörtern. Wer hier etwas ändert, ändert es dort mit – sonst zeigen
 * App und WebApp verschiedene Einheiten für dasselbe Rezept.
 */
export function mengenwort(kategorien: readonly string[], anzahl: number): string {
  const klein = kategorien.map((k) => k.toLowerCase());
  const hat = (...werte: string[]) => werte.some((w) => klein.some((k) => k.includes(w)));

  // Reihenfolge wie in mengenart(): "Marmelade + Gebäck" wird eingekocht, nicht gebacken.
  if (hat('marmelade', 'gelee', 'einkoch')) return anzahl === 1 ? 'Glas' : 'Gläser';
  if (hat('mocktail', 'cocktail', 'smoothie', 'getränk')) return anzahl === 1 ? 'Glas' : 'Gläser';
  if (hat('gebäck', 'kuchen', 'torte')) return anzahl === 1 ? 'Stück' : 'Stücke';
  return anzahl === 1 ? 'Portion' : 'Portionen';
}

/** Nur bestätigte vollständige Serverstände dürfen lokale Löschungen auslösen. */
export function beobachteRezepte(ergebnis: (rezepte: Rezept[]) => void, fehler: () => void): () => void {
  return onSnapshot(query(collection(db, 'rezepte'), orderBy('name')), { includeMetadataChanges: true }, snapshot => {
    if (snapshot.metadata.fromCache || snapshot.metadata.hasPendingWrites) return;
    const rezepte = snapshot.docs.map(d => leseRezept(d.data()));
    if (rezepte.some(r => r.id <= 0) || new Set(rezepte.map(r => r.id)).size !== rezepte.length) { fehler(); return; }
    ergebnis(rezepte);
  }, fehler);
}
