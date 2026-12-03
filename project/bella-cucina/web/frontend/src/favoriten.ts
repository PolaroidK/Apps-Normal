/** Favoriten im persönlichen Kontodokument. Merge erhält historische Alt-Felder. */

import { doc, getDoc, onSnapshot, runTransaction, type Unsubscribe } from 'firebase/firestore';
import { auth, db } from './firebase.ts';

export interface FavoritEintrag {
  rezeptId: number;
  addedBy?: string;
}

async function personalDataVerweis() {
  const nutzer = auth.currentUser;
  if (!nutzer) throw new Error('Nicht angemeldet.');
  const haushalt = (await getDoc(doc(db, 'users', nutzer.uid))).data()?.haushaltId;
  return typeof haushalt === 'string' && haushalt
    ? doc(db, 'haushalte', haushalt, 'bellaCucina', 'favoriten')
    : doc(db, 'users', nutzer.uid, 'bellaCucina', 'personalData');
}

/**
 * Beobachtet die Favoriten laufend.
 *
 * @returns Funktion zum Abmelden des Listeners.
 */
export function beobachteFavoriten(
  onAenderung: (favoriten: FavoritEintrag[]) => void,
  onFehler: (fehler: Error) => void,
): Unsubscribe {
  const nutzer = auth.currentUser;
  if (!nutzer) return () => {};
  let stopFavoriten: Unsubscribe | undefined;
  const stopKonto = onSnapshot(doc(db, 'users', nutzer.uid), (profil) => {
    stopFavoriten?.();
    onAenderung([]);
    const haushalt = profil.data()?.haushaltId;
    const ziel = typeof haushalt === 'string' && haushalt
      ? doc(db, 'haushalte', haushalt, 'bellaCucina', 'favoriten')
      : doc(db, 'users', nutzer.uid, 'bellaCucina', 'personalData');
    stopFavoriten = onSnapshot(
    ziel,
    (schnappschuss) => {
      const roh = schnappschuss.data()?.favoriten;
      const liste = Array.isArray(roh) ? roh : [];
      onAenderung(
        liste
          .map((eintrag) => ({
            rezeptId: Number((eintrag as FavoritEintrag)?.rezeptId),
            addedBy: (eintrag as FavoritEintrag)?.addedBy ?? undefined,
          }))
          .filter((eintrag) => Number.isInteger(eintrag.rezeptId)),
      );
    },
    (fehler) => onFehler(fehler as Error),
  );
  }, (fehler) => onFehler(fehler));
  return () => { stopKonto(); stopFavoriten?.(); };
}

/**
 * Setzt oder entfernt einen Favoriten.
 *
 * Die vollständige Liste wird übergeben, weil das Feld ein Array ist – Firestore
 * kann darin kein einzelnes Element ändern.
 */
export async function schalteFavorit(
  bisher: readonly FavoritEintrag[],
  rezeptId: number,
  addedBy?: string,
): Promise<void> {
  const drin = bisher.some((eintrag) => eintrag.rezeptId === rezeptId);
  const ziel = await personalDataVerweis();
  await runTransaction(db, async (tx) => {
    const stand = (await tx.get(ziel)).data()?.favoriten;
    const aktuell = (Array.isArray(stand) ? stand : []) as FavoritEintrag[];
    const neu = aktuell.filter((eintrag) => eintrag.rezeptId !== rezeptId);
    if (!drin) neu.push({ rezeptId, addedBy });
    tx.set(ziel, { favoriten: neu.map((e) => ({ rezeptId: e.rezeptId, addedBy: e.addedBy ?? null })) }, { merge: true });
  });
}
