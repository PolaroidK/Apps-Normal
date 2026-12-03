/**
 * Liest eine Zeitangabe aus dem Schritttext, um den Timer vorzubelegen.
 *
 * Gleiche Erkennung wie `extrahiereZeit` in KochmodusScreen.kt.
 */
export function zeitAusSchritt(text: string): number {
  const treffer = /(\d+)\s*(Minuten?|min|Std|Stunden?)/i.exec(text);
  if (!treffer) return 0;
  const wert = Number(treffer[1]);
  const einheit = treffer[2].toLowerCase();
  return einheit.startsWith('s') || einheit.startsWith('h') ? wert * 3600 : wert * 60;
}
