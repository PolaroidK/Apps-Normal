/**
 * Ordnet die Zutaten eines **vorhandenen** Rezepts seinen Zubereitungsschritten zu.
 *
 * Der Rezeptimport erzeugt diese Zuordnung mit, aber nicht immer richtig: im Bestand
 * stehen Zutaten in Schritten, in denen sie nicht gebraucht werden. Beim
 * Ameisenkuchen sind die 4 Eier Schritt 1 und 2 zugeordnet – im Kochmodus sieht es
 * nach 8 aus.
 *
 * Regelbasiert lässt sich das nicht beheben: eine Wiederholung kann falsch sein
 * (dieselben 4 Eier) oder richtig (zweimal Öl zum Anbraten, Rotwein zum Ablöschen und
 * später in der Sauce). Diese Unterscheidung braucht das Verständnis des Rezepts.
 *
 * Deshalb ein eigener, schmaler Aufruf: hinein gehen nur Zutatenliste und Schritte,
 * heraus kommt ausschließlich die Zuordnung. Kein Bild, kein Rezepttext, keine
 * Kategorien – das kostet einen Bruchteil eines vollen Imports.
 *
 * Aufgerufen wird er **je Rezept auf ausdrückliche Handlung**, nie in Schleifen oder
 * Stapelläufen (agent-rules.json, Web-Regeln).
 */

import Anthropic from '@anthropic-ai/sdk';
import { ExtraktionsFehler, type Verbrauch } from './extrahieren.ts';

const MODELL = 'claude-opus-5';

/** Interner Marker der App für Gruppenüberschriften in der Zutatenliste. */
const GRUPPEN_MARKER = '[[GRUPPE]]';

export interface Zuordnungsanfrage {
  /** Die flache Zutatenliste des Rezepts, genau wie gespeichert. */
  zutaten: string[];
  /** Die Zubereitungsschritte in ihrer Reihenfolge. */
  zubereitung: string[];
  /** Rezeptname – hilft beim Einordnen unklarer Schritte. */
  name?: string;
}

export interface Zuordnungsergebnis {
  /** Je Schritt die darin verarbeiteten Zutaten. Gleiche Länge wie `zubereitung`. */
  zubereitungZutaten: { zutaten: string[] }[];
  verbrauch: Verbrauch;
}

const SYSTEM_PROMPT = `Du ordnest die Zutaten eines Rezepts seinen Zubereitungsschritten zu.

Du bekommst die Zutatenliste und die Schritte. Gib für **jeden** Schritt an, welche
Zutaten darin verarbeitet werden.

Regeln:

1. Verwende die Zutaten **wortgleich** so, wie sie in der Liste stehen – mit Menge und
   Einheit, ohne Änderung der Schreibweise. Erfinde keine Zutaten und lasse keine
   Angabe weg.
2. Eine Zutat gehört in **den Schritt, in dem sie verarbeitet wird**. Wenn ein Schritt
   sie nur erwähnt ("den Teig von vorhin"), gehört sie nicht dorthin.
3. Eine Zutat darf in mehreren Schritten stehen – **aber nur, wenn sie dort wirklich
   erneut gebraucht wird**. Beispiele:
   - Richtig: "Öl" in einem Schritt zum Anbraten des Fleisches und erneut zum Anbraten
     des Gemüses.
   - Richtig: "Rotwein" zum Ablöschen und später nochmal in die Sauce.
   - Richtig: eine Zutat, die geteilt wird ("die Hälfte der Butter ... die restliche
     Butter").
   - Falsch: dieselben 4 Eier im Teigschritt und nochmal im nächsten Schritt, obwohl
     sie nur einmal in den Teig kommen.
   Im Zweifel ordne eine Zutat **nur einmal** zu, und zwar dort, wo sie zuerst
   verarbeitet wird.
4. Nennt ein Schritt eine Gruppe ("Alle Zutaten für den Teig verkneten", "Für den
   Guss"), gehören die Zutaten dieser Gruppe dorthin – auch wenn sie nicht einzeln
   aufgezählt sind.
5. Schritte ohne Zutaten bekommen eine leere Liste. Das ist der Normalfall bei
   Vorheizen, Ruhen, Kühlen, Servieren.
6. Achte auf Zutaten, die zu einem späteren Rezeptteil gehören (Guss, Sauce, Deko).
   Sie gehören nicht in den Teigschritt, nur weil sie in der Liste stehen.

Antworte ausschließlich im vorgegebenen JSON-Format.`;

function baueSchema(anzahlSchritte: number) {
  return {
    type: 'object',
    properties: {
      zubereitungZutaten: {
        type: 'array',
        description:
          `Genau ${anzahlSchritte} Einträge, einer je Zubereitungsschritt, in derselben ` +
          'Reihenfolge. Auch Schritte ohne Zutaten bekommen einen Eintrag mit leerer Liste.',
        // Kein minItems/maxItems: die API unterstützt für Arrays nur die Werte 0 und 1
        // und lehnt alles andere mit 400 ab. Die Länge wird stattdessen unten beim
        // Auswerten erzwungen - dort muss sie ohnehin geprüft werden, weil eine
        // verschobene Zuordnung im Kochmodus die falschen Zutaten hervorhebt.
        items: {
          type: 'object',
          properties: {
            zutaten: {
              type: 'array',
              description:
                'Die in diesem Schritt verarbeiteten Zutaten, wortgleich aus der ' +
                'Zutatenliste. Leere Liste, wenn der Schritt keine Zutat verarbeitet.',
              // Bewusst **kein** enum mit den erlaubten Zutaten: mit dieser
              // Einschränkung lieferte das Modell für ein vierschrittiges Rezept
              // viermal dieselbe Zutat und danach nur noch leere Listen. Die
              // wortgleiche Übernahme fordert stattdessen der Prompt, und beim
              // Auswerten wird gegen die Zutatenliste abgeglichen.
              items: { type: 'string' },
            },
          },
          required: ['zutaten'],
          additionalProperties: false,
        },
      },
    },
    required: ['zubereitungZutaten'],
    additionalProperties: false,
  } as const;
}

export function leseZuordnungsanfrage(rohdaten: unknown): Zuordnungsanfrage {
  if (typeof rohdaten !== 'object' || rohdaten === null) {
    throw new ExtraktionsFehler('Der Anfragekörper muss ein JSON-Objekt sein.');
  }
  const { zutaten, zubereitung, name } = rohdaten as Record<string, unknown>;

  const istTextliste = (wert: unknown) =>
    Array.isArray(wert) && wert.every((eintrag) => typeof eintrag === 'string');

  if (!istTextliste(zutaten) || (zutaten as string[]).length === 0) {
    throw new ExtraktionsFehler('Das Feld "zutaten" muss eine nicht leere Liste von Texten sein.');
  }
  if (!istTextliste(zubereitung) || (zubereitung as string[]).length === 0) {
    throw new ExtraktionsFehler(
      'Das Feld "zubereitung" muss eine nicht leere Liste von Texten sein.',
    );
  }
  if ((zubereitung as string[]).length > 40) {
    throw new ExtraktionsFehler('Mehr als 40 Zubereitungsschritte werden nicht unterstützt.');
  }

  return {
    zutaten: zutaten as string[],
    zubereitung: zubereitung as string[],
    name: typeof name === 'string' ? name : undefined,
  };
}

export async function ordneZu(
  anfrage: Zuordnungsanfrage,
  apiSchluessel: string,
): Promise<Zuordnungsergebnis> {
  // Gruppenüberschriften sind keine Zutaten und dürfen nie in der Zuordnung landen.
  const zutaten = anfrage.zutaten.filter((z) => !z.startsWith(GRUPPEN_MARKER));
  if (zutaten.length === 0) {
    throw new ExtraktionsFehler('Das Rezept hat keine Zutaten, die sich zuordnen ließen.');
  }

  const client = new Anthropic({ apiKey: apiSchluessel });

  // Die Gruppenüberschriften bleiben im Text erhalten - sie sagen der Erkennung,
  // welche Zutat zu welchem Rezeptteil gehört, und genau daran scheitert der Bestand.
  const eingabe = [
    anfrage.name ? `Rezept: ${anfrage.name}` : '',
    '',
    'Zutatenliste:',
    ...anfrage.zutaten.map((z) =>
      z.startsWith(GRUPPEN_MARKER) ? `\n[${z.replace(GRUPPEN_MARKER, '').trim()}]` : `- ${z}`,
    ),
    '',
    'Zubereitungsschritte:',
    ...anfrage.zubereitung.map((s, i) => `${i + 1}. ${s}`),
  ]
    .filter((zeile) => zeile !== '')
    .join('\n');

  let antwort;
  try {
    antwort = await client.messages.create({
      model: MODELL,
      max_tokens: 4000,
      system: SYSTEM_PROMPT,
      output_config: {
        effort: 'medium',
        format: { type: 'json_schema', schema: baueSchema(anfrage.zubereitung.length) },
      },
      messages: [{ role: 'user', content: eingabe }],
    });
  } catch (fehler) {
    const status = (fehler as { status?: number }).status;
    const meldung = (fehler as Error).message ?? String(fehler);
    console.error('Zuordnung fehlgeschlagen', status, meldung);

    if (status === 401 || status === 403) {
      throw new ExtraktionsFehler(
        'Die Erkennung lehnt den Zugang ab. Der API-Schlüssel ist ungültig oder wurde widerrufen.',
      );
    }
    if (status === 429) {
      throw new ExtraktionsFehler(
        'Zu viele Anfragen in kurzer Zeit. Bitte einen Moment warten und erneut versuchen.',
      );
    }
    if (status === 402 || /credit|balance|quota|insufficient/i.test(meldung)) {
      throw new ExtraktionsFehler(
        'Das Guthaben der Erkennung ist aufgebraucht. Bitte in der Anthropic-Console aufladen.',
      );
    }
    if (status === 529 || status === 503) {
      throw new ExtraktionsFehler(
        'Die Erkennung ist zurzeit überlastet. Bitte in einigen Minuten erneut versuchen.',
      );
    }
    throw new ExtraktionsFehler(`Die Zuordnung ist fehlgeschlagen: ${meldung}`);
  }

  if (antwort.stop_reason === 'max_tokens') {
    throw new ExtraktionsFehler('Das Rezept hat zu viele Schritte für einen Durchgang.');
  }

  const text = antwort.content.find((block) => block.type === 'text')?.text;
  if (!text) throw new ExtraktionsFehler('Die Antwort enthielt keine Zuordnung.');

  let ergebnis: { zubereitungZutaten?: { zutaten?: string[] }[] };
  try {
    ergebnis = JSON.parse(text);
  } catch (fehler) {
    throw new ExtraktionsFehler(`Die Antwort war kein gültiges JSON: ${(fehler as Error).message}`);
  }

  const roh = ergebnis.zubereitungZutaten ?? [];

  /**
   * Bildet eine gelieferte Zutat auf den wortgleichen Eintrag der Liste ab.
   *
   * Der Kochmodus vergleicht die Zuordnung mit der Zutatenliste; eine abgewandelte
   * Schreibweise findet er nicht wieder. Kleine Abweichungen ("4 Eier" statt
   * "4 Eier ") sollen deshalb nicht verloren gehen, erfundene Zutaten aber schon.
   */
  const vereinheitliche = (gelieferte: string): string | null => {
    if (zutaten.includes(gelieferte)) return gelieferte;
    const schluessel = (t: string) => t.toLowerCase().replace(/[^a-zäöüß0-9]/g, '');
    const treffer = zutaten.find((z) => schluessel(z) === schluessel(gelieferte));
    return treffer ?? null;
  };

  // Auf die Schrittanzahl bringen: das Modell liefert gelegentlich zu wenige oder zu
  // viele Einträge, und eine verschobene Zuordnung hebt im Kochmodus die falschen
  // Zutaten hervor. Doppelte innerhalb eines Schritts fallen weg.
  const zubereitungZutaten = anfrage.zubereitung.map((_, index) => {
    const gefiltert = (roh[index]?.zutaten ?? [])
      .map(vereinheitliche)
      .filter((z): z is string => z !== null);
    return { zutaten: [...new Set(gefiltert)] };
  });

  return {
    zubereitungZutaten,
    verbrauch: {
      eingabeTokens: antwort.usage.input_tokens,
      ausgabeTokens: antwort.usage.output_tokens,
    },
  };
}
