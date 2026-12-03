/** Anmeldung, Importberechtigung und Anzeigename für Rezepte und Favoriten. */

import { doc, getDoc } from 'firebase/firestore';
import { auth, db } from './firebase.ts';

/**
 * Anzeigename des angemeldeten Kontos.
 *
 * Rückfall ist der Teil der E-Mail vor dem @ – besser als ein leeres Feld, wenn
 * das Konto ohne Namen angelegt wurde.
 */
export async function ladeAnzeigename(): Promise<string | undefined> {
  const nutzer = auth.currentUser;
  if (!nutzer) return undefined;

  try {
    const konto = await getDoc(doc(db, 'users', nutzer.uid));
    const name = konto.data()?.name;
    if (typeof name === 'string' && name.trim()) return name.trim();
  } catch {
    // Ohne Kontodokument bleibt der Rückfall.
  }
  return nutzer.email?.split('@')[0] || undefined;
}

/** Die uid des Kontos mit Schreibrechten auf zentrale Bestandsdaten. */
export const IMPORTEUR_UID = 'OHKvBQmTHxaUBImcnjbOZCUbL172';

/** Prüft, ob das angemeldete Konto der Importeur ist. */
export function istImporteur(): boolean {
  return auth.currentUser?.uid === IMPORTEUR_UID;
}
