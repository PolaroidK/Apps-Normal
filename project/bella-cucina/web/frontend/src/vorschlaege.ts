/**
 * Verwaltung von Rezeptvorschlägen im Firestore.
 *
 * Jedes Konto kann Rezepte vorschlagen, die der Importeur dann sichtet und
 * gegebenenfalls übernimmt.
 */

import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  getDocs,
  orderBy,
  query,
  serverTimestamp,
  updateDoc,
  where,
} from 'firebase/firestore';
import { auth, db } from './firebase.ts';
import { istImporteur } from './konto.ts';

export type VorschlagStatus = 'offen' | 'erledigt' | 'abgelehnt';

export interface Vorschlag {
  id: string;
  name: string;
  adresse: string;
  notiz: string;
  vorgeschlagenVon: string;
  vorgeschlagenVonName: string;
  status: VorschlagStatus;
  erstelltAm: any;
}

/** Sendet einen neuen Rezeptvorschlag ab. */
export async function sendeVorschlag(daten: {
  name: string;
  adresse: string;
  notiz: string;
}): Promise<void> {
  const nutzer = auth.currentUser;
  if (!nutzer) throw new Error('Nicht angemeldet.');

  if (!daten.name.trim() && !daten.adresse.trim() && !daten.notiz.trim()) {
    throw new Error('Der Vorschlag ist leer.');
  }

  await addDoc(collection(db, 'vorschlaege'), {
    name: daten.name.trim(),
    adresse: daten.adresse.trim(),
    notiz: daten.notiz.trim(),
    vorgeschlagenVon: nutzer.uid,
    vorgeschlagenVonName: nutzer.email?.split('@')[0] || 'Unbekannt',
    status: 'offen',
    erstelltAm: serverTimestamp(),
  });
}

/** Lädt die eigenen Vorschläge des angemeldeten Kontos. */
export async function ladeEigeneVorschlaege(): Promise<Vorschlag[]> {
  const nutzer = auth.currentUser;
  if (!nutzer) return [];

  const schnappschuss = await getDocs(
    query(
      collection(db, 'vorschlaege'),
      where('vorgeschlagenVon', '==', nutzer.uid),
      orderBy('erstelltAm', 'desc'),
    ),
  );

  return schnappschuss.docs.map((d) => ({ id: d.id, ...d.data() } as Vorschlag));
}

/** Lädt alle noch nicht bearbeiteten Vorschläge (nur für den Importeur). */
export async function ladeOffeneVorschlaege(): Promise<Vorschlag[]> {
  if (!istImporteur()) return [];

  const schnappschuss = await getDocs(
    query(
      collection(db, 'vorschlaege'),
      where('status', '==', 'offen'),
      orderBy('erstelltAm', 'asc'),
    ),
  );

  return schnappschuss.docs.map((d) => ({ id: d.id, ...d.data() } as Vorschlag));
}

/** Markiert einen Vorschlag als übernommen. */
export async function erledigeVorschlag(id: string): Promise<void> {
  if (!istImporteur()) return;
  await updateDoc(doc(db, 'vorschlaege', id), { status: 'erledigt' });
}

/** Markiert einen Vorschlag als abgelehnt. */
export async function lehneVorschlagAb(id: string): Promise<void> {
  if (!istImporteur()) return;
  await updateDoc(doc(db, 'vorschlaege', id), { status: 'abgelehnt' });
}

/** Löscht einen eigenen, noch offenen Vorschlag. */
export async function zieheVorschlagZurueck(id: string): Promise<void> {
  await deleteDoc(doc(db, 'vorschlaege', id));
}
