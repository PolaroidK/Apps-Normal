import { mengenwort, type Rezept } from './rezepte.ts';

export const MAX_LINK_LENGTH = 8000;

export interface KorbiUebergabe {
  schema: 'com.yvesproductivity.korbi.ingredients';
  version: 1;
  requestId: string;
  source: { app: 'de.solvex.bellacucina'; platform: 'web' };
  recipe: { id: string; name: string; yieldCount: number; yieldUnit: string };
  items: { text: string }[];
}

/** Derselbe verlustfreie Vertrag wie Android: project/bella-cucina/docs/KORBI-UEBERGABE.md. */
export function erstelleKorbiUebergabe(
  rezept: Rezept,
  zutaten: string[],
  requestId: string = crypto.randomUUID(),
): KorbiUebergabe {
  const auswahl = zutaten.filter((text) => text.trim() && !text.trimStart().startsWith('[[GRUPPE]]'));
  if (!requestId.trim()) throw new Error('Die Übergabekennung fehlt.');
  if (!auswahl.length) throw new Error('Es sind keine Zutaten ausgewählt.');
  if (auswahl.length > 200) throw new Error('Bitte höchstens 200 Zutaten auf einmal übergeben.');
  if (!auswahl.every((text) => rezept.zutaten.includes(text))) throw new Error('Die Zutat gehört nicht zum Rezept.');
  const daten: KorbiUebergabe = {
    schema: 'com.yvesproductivity.korbi.ingredients',
    version: 1,
    requestId,
    source: { app: 'de.solvex.bellacucina', platform: 'web' },
    recipe: {
      id: String(rezept.id), name: rezept.name, yieldCount: rezept.portionen,
      yieldUnit: mengenwort(rezept.kategorien, rezept.portionen),
    },
    items: auswahl.map((text) => ({ text })),
  };
  if (new TextEncoder().encode(JSON.stringify(daten)).length > 65536) {
    throw new Error('Die Zutaten sind zu umfangreich. Bitte weniger auf einmal übergeben.');
  }
  return daten;
}

/** Ein expliziter Klick öffnet den registrierten Korbi-Empfänger, ohne fremden Server. */
export function korbiLink(daten: KorbiUebergabe): string {
  const link = `korbi://import?payload=${encodeURIComponent(JSON.stringify(daten))}`;
  if (link.length > MAX_LINK_LENGTH) {
    throw new Error('Für einen App-Link sind das zu viele Zutaten. Bitte einzelne Zutaten übergeben.');
  }
  return link;
}
