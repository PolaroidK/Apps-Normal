/**
 * Lädt eine Rezeptseite und bereitet sie für die Erkennung auf.
 *
 * Rezeptportale (Chefkoch, HelloFresh, Familienkost und die meisten anderen)
 * liefern ihre Rezepte zusätzlich als strukturierte Daten nach schema.org/Recipe
 * im Kopf der Seite. Diese Daten sind sauberer, vollständiger und deutlich
 * kürzer als der sichtbare Seitentext – sie enthalten weder Navigation noch
 * Werbung. Wo sie vorhanden sind, werden sie bevorzugt.
 *
 * Fällt das weg, bleibt der Rückfall auf den Seitentext.
 */

/** Obergrenze für den an die Erkennung gegebenen Text – begrenzt die Kosten. */
const MAX_TEXT_ZEICHEN = 24_000;

/** Obergrenze für ein mitgeladenes Rezeptbild. */
const MAX_BILD_BYTES = 5 * 1024 * 1024;

export interface Bildvorschlag {
  /** Base64 ohne Data-URL-Präfix. */
  daten: string;
  medientyp: string;
  herkunft: string;
}

export interface UrlQuelle {
  text: string;
  /** Woher der Text kommt – für die Anzeige im Prüfformular. */
  quellenart: 'strukturierte Daten' | 'Seitentext';
  bild?: Bildvorschlag;
}

export class UrlFehler extends Error {}

function pruefeAdresse(rohwert: string): URL {
  let adresse: URL;
  try {
    adresse = new URL(rohwert);
  } catch {
    throw new UrlFehler('Das ist keine gültige Adresse.');
  }
  if (adresse.protocol !== 'https:' && adresse.protocol !== 'http:') {
    throw new UrlFehler('Nur http- und https-Adressen werden geladen.');
  }
  return adresse;
}

async function ladeSeite(adresse: URL): Promise<string> {
  const antwort = await fetch(adresse, {
    headers: {
      // Ohne erkennbaren Browser liefern manche Portale eine Sperrseite.
      'User-Agent':
        'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126 Safari/537.36',
      'Accept-Language': 'de-DE,de;q=0.9',
    },
  });
  if (!antwort.ok) {
    throw new UrlFehler(`Die Seite antwortete mit ${antwort.status}.`);
  }
  return await antwort.text();
}

/** Sammelt alle JSON-LD-Blöcke und findet darin Rezepte. */
function findeRezeptDaten(html: string): Record<string, unknown> | undefined {
  const bloecke = [...html.matchAll(/<script[^>]*type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi)];

  const kandidaten: unknown[] = [];
  for (const block of bloecke) {
    try {
      const geparst: unknown = JSON.parse(block[1].trim());
      // JSON-LD erlaubt ein Objekt, ein Array oder einen @graph-Container.
      if (Array.isArray(geparst)) kandidaten.push(...geparst);
      else if (geparst && typeof geparst === 'object') {
        const objekt = geparst as Record<string, unknown>;
        kandidaten.push(objekt);
        if (Array.isArray(objekt['@graph'])) kandidaten.push(...objekt['@graph']);
      }
    } catch {
      // Ein defekter Block darf die übrigen nicht verhindern.
      continue;
    }
  }

  return kandidaten.find((eintrag): eintrag is Record<string, unknown> => {
    if (!eintrag || typeof eintrag !== 'object') return false;
    const typ = (eintrag as Record<string, unknown>)['@type'];
    const typen = Array.isArray(typ) ? typ : [typ];
    return typen.some((t) => typeof t === 'string' && t.toLowerCase() === 'recipe');
  });
}

/**
 * Felder, die für ein Rezept zählen. Alles andere fliegt raus.
 *
 * Das ist keine Feinoptimierung, sondern nötig: Rezeptportale hängen an ihre
 * strukturierten Daten die komplette Kommentarspalte. Bei familienkost.de sind
 * 55.000 von 59.000 Zeichen Nutzerkommentare, und `recipeIngredient` steht erst
 * an Position 58.000 – hinter jeder vernünftigen Längengrenze. Ein Zuschnitt auf
 * diese Felder lässt aus 59.000 Zeichen 1.400 werden und senkt die Kosten je
 * Import um etwa eine Größenordnung.
 */
const REZEPTFELDER = [
  'name',
  'description',
  'recipeIngredient',
  'recipeInstructions',
  'recipeYield',
  'prepTime',
  'cookTime',
  'totalTime',
  'recipeCategory',
  'recipeCuisine',
  'keywords',
] as const;

/** Behält nur die Felder, die ein Rezept beschreiben. */
function schlankeRezeptdaten(daten: Record<string, unknown>): Record<string, unknown> {
  const ergebnis: Record<string, unknown> = {};
  for (const feld of REZEPTFELDER) {
    if (daten[feld] !== undefined && daten[feld] !== null && daten[feld] !== '') {
      ergebnis[feld] = daten[feld];
    }
  }
  return ergebnis;
}

/** Zieht die Bildadresse aus den Rezeptdaten oder dem og:image der Seite. */
function findeBildAdresse(daten: Record<string, unknown> | undefined, html: string): string | undefined {
  const bild = daten?.image;
  const ausDaten = (() => {
    if (typeof bild === 'string') return bild;
    if (Array.isArray(bild)) {
      const erstes = bild[0];
      if (typeof erstes === 'string') return erstes;
      if (erstes && typeof erstes === 'object') {
        const url = (erstes as Record<string, unknown>).url;
        if (typeof url === 'string') return url;
      }
    }
    if (bild && typeof bild === 'object') {
      const url = (bild as Record<string, unknown>).url;
      if (typeof url === 'string') return url;
    }
    return undefined;
  })();
  if (ausDaten) return ausDaten;

  const og = html.match(
    /<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']/i,
  );
  return og?.[1];
}

async function ladeBild(rohadresse: string, basis: URL): Promise<Bildvorschlag | undefined> {
  let adresse: URL;
  try {
    adresse = new URL(rohadresse, basis);
  } catch {
    return undefined;
  }

  try {
    const antwort = await fetch(adresse);
    if (!antwort.ok) return undefined;

    const medientyp = antwort.headers.get('content-type')?.split(';')[0] ?? '';
    if (!medientyp.startsWith('image/')) return undefined;

    const puffer = await antwort.arrayBuffer();
    if (puffer.byteLength > MAX_BILD_BYTES) return undefined;

    // In Blöcken kodieren: String.fromCharCode(...alles) sprengt bei großen
    // Bildern den Aufrufstapel.
    const bytes = new Uint8Array(puffer);
    let roh = '';
    for (let i = 0; i < bytes.length; i += 8192) {
      roh += String.fromCharCode(...bytes.subarray(i, i + 8192));
    }

    return { daten: btoa(roh), medientyp, herkunft: adresse.href };
  } catch {
    // Ein fehlendes Bild ist kein Grund, den Import scheitern zu lassen.
    return undefined;
  }
}

/** Entfernt Markup und verdichtet Leerraum. */
function alsText(html: string): string {
  return html
    .replace(/<script[\s\S]*?<\/script>/gi, ' ')
    .replace(/<style[\s\S]*?<\/style>/gi, ' ')
    .replace(/<nav[\s\S]*?<\/nav>/gi, ' ')
    .replace(/<footer[\s\S]*?<\/footer>/gi, ' ')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<\/(p|div|li|h[1-6]|tr)>/gi, '\n')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&nbsp;/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&quot;/g, '"')
    .replace(/&#(\d+);/g, (_, code: string) => String.fromCharCode(Number(code)))
    .replace(/[ \t]+/g, ' ')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

export async function ladeVonUrl(rohadresse: string): Promise<UrlQuelle> {
  const adresse = pruefeAdresse(rohadresse);
  const html = await ladeSeite(adresse);

  const daten = findeRezeptDaten(html);
  const bildAdresse = findeBildAdresse(daten, html);
  const bild = bildAdresse ? await ladeBild(bildAdresse, adresse) : undefined;

  if (daten) {
    const schlank = schlankeRezeptdaten(daten);
    // Enthalten die Daten keine Zutaten und keine Schritte, sind sie unbrauchbar –
    // dann ist der Seitentext die bessere Quelle.
    if (schlank.recipeIngredient || schlank.recipeInstructions) {
      return {
        text:
          `Strukturierte Rezeptdaten der Seite ${adresse.href}:\n\n` +
          JSON.stringify(schlank, null, 2).slice(0, MAX_TEXT_ZEICHEN),
        quellenart: 'strukturierte Daten',
        bild,
      };
    }
  }

  const text = alsText(html);
  if (text.length < 200) {
    throw new UrlFehler(
      'Die Seite enthielt kaum Text. Möglicherweise lädt sie ihren Inhalt erst im ' +
        'Browser nach – dann hilft es, den Rezepttext von Hand einzufügen.',
    );
  }

  return {
    text: `Seitentext von ${adresse.href}:\n\n${text.slice(0, MAX_TEXT_ZEICHEN)}`,
    quellenart: 'Seitentext',
    bild,
  };
}
