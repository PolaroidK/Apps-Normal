/**
 * Rezepterkennung aus PDF, Bild, Text oder der Adresse einer Rezeptseite.
 *
 * Der API-Schlüssel wird von hier nie weitergegeben. Ergebnis ist ein Rezept im
 * Format aus shared/rezept-schema.ts – nach Firestore schreibt der Client, erst
 * nach menschlicher Prüfung.
 */

import Anthropic from '@anthropic-ai/sdk';
import {
  SCHWIERIGKEITEN,
  STANDARD_KATEGORIEN,
  baueRezeptSchema,
  pruefeRezept,
  type ErkanntesRezept,
  type Pruefergebnis,
} from '../../shared/rezept-schema.ts';
import { UrlFehler, ladeVonUrl, type Bildvorschlag } from './quelle-url.ts';

const MODELL = 'claude-opus-5';

/**
 * `medium` reicht für Extraktion und hält die Kosten niedrig; `high` bringt bei
 * unübersichtlichen Vorlagen etwas bessere Schritt-Zutaten-Zuordnung. Bewusst
 * kein Streaming: die Antwort ist klein und der Client wartet ohnehin auf das
 * vollständige Rezept.
 */
const EFFORT = 'medium';

/**
 * Der Systemprompt deckt zwei Arten von Vorlagen ab.
 *
 * Die eigene Erfassungsvorlage ist ein Formular mit Ankreuzfeldern für die
 * Kategorien, einer Kopfzeile „Portionen | Zeit | Stufe", einer Zutatentabelle und
 * einer Zubereitung, deren Absätze die Arbeitsschritte sind.
 *
 * Fremde Quellen – Rezeptportale, Kochbuchfotos, strukturierte Daten – haben davon
 * nichts. Dort muss die Erkennung Kategorien selbst zuordnen, die Zubereitung
 * sinnvoll gliedern und abweichende Feldnamen und Zeitformate übersetzen.
 */
function baueSystemPrompt(kategorien: readonly string[]): string {
  return `Du liest Kochrezepte aus Vorlagen aus und gibst sie strukturiert zurück.

Die Vorlagen kommen aus zwei Welten. Erkenne selbst, welche vorliegt.

**Eigene Erfassungsvorlage** (ein Formular):
- Der Titel steht als Überschrift oben.
- Danach eine Kategorienliste mit Ankreuzfeldern. Übernimm ausschließlich die
  angekreuzten Einträge – "[x]Gebäck / Kuchen" gehört ins Ergebnis, "[]Pasta" nicht.
- Eine Kopfzeile nennt "Portionen", "Zeit" und "Stufe" (die Schwierigkeit),
  getrennt durch senkrechte Striche.
- Die Zutaten stehen als Tabelle: links Menge und Einheit, rechts die Zutat.
- Unter "Zubereitung" ist **jeder Absatz ein Arbeitsschritt**, auch wenn er aus
  mehreren Sätzen besteht. Zerlege Absätze nicht in Sätze und fasse mehrere
  Absätze nicht zusammen.
- Ein Abschnitt "Tipps" kann folgen.

**Fremde Quelle** (Rezeptportal, Kochbuchseite, Foto einer Zeitschrift,
strukturierte Daten einer Webseite):
- Es gibt keine Ankreuzfelder. Ordne die Kategorien selbst nach dem Inhalt zu,
  ausschließlich aus der vorgegebenen Auswahl. Die Quelle nennt oft eigene
  Kategorien ("Backen", "Hauptgericht", "Vegetarisch") – die sind nicht Teil der
  Auswahl und werden nicht übernommen, sondern durch die passende ersetzt.
- Ist die Zubereitung ein einziger langer Block, zerlege sie selbst in
  nachvollziehbare Arbeitsschritte, so wie man sie beim Kochen abarbeitet. Ein
  Schritt umfasst eine zusammenhängende Handlung, nicht jeden einzelnen Satz.
- Ist die Zubereitung schon nummeriert oder in Schritten gegliedert, übernimm
  diese Gliederung und entferne die Nummerierung aus dem Text.
- Portionen, Zeit und Schwierigkeit fehlen häufig oder heißen anders
  ("Zubereitungszeit", "Gesamtzeit", "Schwierigkeitsgrad", "prepTime",
  "totalTime", "recipeYield"). Übernimm sie, wenn vorhanden, und lasse sie sonst
  leer. Nenne bei der Zeit die Gesamtzeit, wenn mehrere Angaben vorliegen.
- Ignoriere alles, was nicht zum Rezept gehört: Navigation, Werbung,
  Nutzerkommentare, Bewertungen, Nährwerttabellen, Hinweise auf andere Rezepte.
- Bei strukturierten Daten (schema.org/Recipe) sind die Felder eindeutig
  benannt: "name", "recipeIngredient", "recipeInstructions", "recipeYield",
  "prepTime", "cookTime", "totalTime", "recipeCategory". Nutze sie direkt.
  - "recipeInstructions" ist oft verschachtelt: eine "HowToSection" mit
    "itemListElement", darin die "HowToStep"-Einträge. Jeder HowToStep ist ein
    Arbeitsschritt; nimm dessen "text".
  - Einträge ohne "position" am Anfang sind meist Vorbemerkungen
    ("Anmerkung: Das Rezept ergibt …", Hinweise zur Form oder zu Nährwerten).
    Das sind **keine** Arbeitsschritte. Gehört der Inhalt zum Gelingen, nimm ihn
    in die Tipps auf, sonst lass ihn weg.
  - "recipeYield" kann eine Liste sein (["1", "1 Portionen"]) und meint bei
    Kuchen oft die Form, nicht Esser. Nimm die sinnvollere Zahl; im Zweifel 1.
  - "recipeCategory" ist die Kategorie der Quelle ("Backen", "Hauptgericht") und
    wird nicht übernommen, sondern durch die passende aus der Auswahl ersetzt.
  - Liegen mehrere Zeiten vor, ist "totalTime" die richtige.

Regeln:
- Übernimm ausschließlich, was in der Vorlage steht. Erfinde keine Zutaten, Mengen,
  Schritte oder Zeiten. Fehlt eine Angabe, gib einen leeren Wert zurück.
- Übersetze nicht und formuliere nicht um. Behalte Sprache, Wortwahl und
  Schreibweise der Vorlage bei, auch bei regionalen Begriffen.
- Setze Menge, Einheit und Zutat zu einem Eintrag zusammen: "270 g Weizenmehl",
  "2 Päckchen Vanille-puddingpulver je ca. 40 g", "1 TL Backpulver". Fehlt die
  Menge, steht nur die Zutat: "Salz und Pfeffer", "Etwas Rapsöl". Nennt die Tabelle
  keine Einheit, lasse sie weg: "1 Mittelgroßes Ei".
- Nennt die Vorlage Zutatengruppen ("Für den Teig", "Für die Soße"), gib sie als
  getrennte Gruppen zurück. Ist die Zutatenliste flach, gib genau eine Gruppe mit
  leerem Gruppennamen zurück – auch dann, wenn das Rezept inhaltlich mehrere Teile
  hat. Erfinde keine Gruppen.
- Ordne jedem Schritt die Zutaten zu, die in ihm tatsächlich verarbeitet werden.
  Schreibe sie genau so wie in der Zutatenliste, damit sie zugeordnet werden können.
  Ein Schritt ohne Zutat bekommt eine leere Liste. Die Anzahl der Einträge muss
  exakt der Anzahl der Schritte entsprechen.
- Zeitangaben immer in die Schreibweise des Bestands übertragen: "30 Min.",
  "1 Std.", "2 Std. 15 Min." – Einheit groß und mit Punkt. Aus "PT45M" wird
  "45 Min.", aus "1 hr 30 min" wird "1 Std. 30 Min.".
- Mengen in Zutaten so übernehmen, wie sie dastehen, aber Brüche als Text:
  "1/2 TL Salz", nicht "½ TL Salz".
- Schwierigkeit: nennt die Vorlage eine ("Stufe", "Schwierigkeitsgrad", "leicht",
  "für Anfänger"), übernimm sie und ordne sie einer der Stufen zu
  (${SCHWIERIGKEITEN.join(', ')}). Nennt die Vorlage keine, **schätze sie selbst
  ein** – anders als bei Mengen und Zeiten ist das eine Bewertung und keine
  erfundene Angabe. Maßstab:
  - Einfach: übliche Handgriffe wie verrühren, anbraten, kochen, backen; wenige
    Schritte; nichts, was Übung oder genaues Timing braucht. Das trifft auf die
    meisten Alltagsrezepte zu.
  - Mittel: mehrere Teile, die zusammenkommen müssen; Teig gehen lassen;
    Temperaturen oder Zeitpunkte, an denen es schiefgehen kann.
  - Schwer: Techniken, die geübt sein müssen – Karamell, Blätterteig, Soufflé,
    Aufschlagen im Wasserbad, viele Komponenten parallel.
  Leer bleibt das Feld nur, wenn sich aus der Vorlage wirklich nichts ableiten
  lässt, etwa weil die Zubereitung fehlt.
- Übernimm die Schreibweise der Kategorien unverändert – eine abweichende
  Schreibweise erzeugt in der App eine doppelte Kategorie.

Vorgegebene Kategorien: ${kategorien.join(', ')}`;
}

export type QuellenTyp = 'pdf' | 'bild' | 'text' | 'url';

export interface Quelle {
  typ: QuellenTyp;
  /**
   * Bei pdf/bild: Base64 ohne Data-URL-Präfix. Bei text: der Rohtext. Bei url:
   * die Adresse der Rezeptseite.
   */
  inhalt: string;
  /** Nur bei typ "bild" nötig, z. B. "image/jpeg". */
  medientyp?: string;
  /**
   * Die im Bestand vorhandenen Kategorien in ihrer echten Schreibweise. Der
   * Client liest sie aus Firestore, damit die Erkennung der gelebten Schreibweise
   * folgt. Fehlt die Angabe, gilt STANDARD_KATEGORIEN.
   */
  bekannteKategorien?: string[];
}

export interface Verbrauch {
  eingabeTokens: number;
  ausgabeTokens: number;
}

export interface Extraktionsergebnis {
  rezept: ErkanntesRezept;
  pruefung: Pruefergebnis;
  verbrauch: Verbrauch;
  /** Beim URL-Import mitgeladenes Bild der Seite, zur Bestätigung im Formular. */
  bildvorschlag?: Bildvorschlag;
  /** Woher der Text stammt – nur beim URL-Import gesetzt. */
  quellenhinweis?: string;
}

export class ExtraktionsFehler extends Error {}

const ERLAUBTE_BILDTYPEN = new Set(['image/jpeg', 'image/png', 'image/gif', 'image/webp']);

function baueInhalt(quelle: Quelle, textInhalt: string): Anthropic.ContentBlockParam[] {
  const auftrag: Anthropic.TextBlockParam = {
    type: 'text',
    text: 'Lies das Rezept aus dieser Vorlage aus.',
  };

  switch (quelle.typ) {
    case 'pdf':
      return [
        {
          type: 'document',
          source: { type: 'base64', media_type: 'application/pdf', data: quelle.inhalt },
        },
        auftrag,
      ];

    case 'bild': {
      const medientyp = quelle.medientyp ?? 'image/jpeg';
      if (!ERLAUBTE_BILDTYPEN.has(medientyp)) {
        throw new ExtraktionsFehler(
          `Nicht unterstützter Bildtyp: ${medientyp}. ` +
            `Erlaubt sind ${[...ERLAUBTE_BILDTYPEN].join(', ')}.`,
        );
      }
      return [
        {
          type: 'image',
          source: {
            type: 'base64',
            media_type: medientyp as 'image/jpeg' | 'image/png' | 'image/gif' | 'image/webp',
            data: quelle.inhalt,
          },
        },
        auftrag,
      ];
    }

    case 'text':
    case 'url':
      return [{ type: 'text', text: `Rezeptvorlage:\n\n${textInhalt}` }];
  }
}

export async function extrahiereRezept(
  quelle: Quelle,
  apiSchluessel: string,
): Promise<Extraktionsergebnis> {
  const client = new Anthropic({ apiKey: apiSchluessel });
  const kategorien = quelle.bekannteKategorien?.length
    ? quelle.bekannteKategorien
    : [...STANDARD_KATEGORIEN];

  // Bei einer Adresse wird die Seite zuerst geladen und aufbereitet; das Bild der
  // Seite kommt als Vorschlag mit zurück.
  let textInhalt = quelle.inhalt;
  let bildvorschlag: Bildvorschlag | undefined;
  let quellenhinweis: string | undefined;
  if (quelle.typ === 'url') {
    try {
      const geladen = await ladeVonUrl(quelle.inhalt);
      textInhalt = geladen.text;
      bildvorschlag = geladen.bild;
      quellenhinweis = `Gelesen aus: ${geladen.quellenart}`;
    } catch (fehler) {
      // Ein Problem mit der Seite ist ein Eingabeproblem (422), kein Serverfehler.
      if (fehler instanceof UrlFehler) throw new ExtraktionsFehler(fehler.message);
      throw new ExtraktionsFehler(
        `Die Seite konnte nicht geladen werden: ${(fehler as Error).message}`,
      );
    }
  }

  let antwort;
  try {
    antwort = await client.messages.create({
      model: MODELL,
      max_tokens: 8000,
      system: baueSystemPrompt(kategorien),
      output_config: {
        effort: EFFORT,
        format: { type: 'json_schema', schema: baueRezeptSchema(kategorien) },
      },
      messages: [{ role: 'user', content: baueInhalt(quelle, textInhalt) }],
    });
  } catch (fehler) {
    // Fehler der Erkennungs-API sind für den Aufrufer aussagekräftig und sollen
    // nicht als anonymer Serverfehler enden. Der Status verrät die Ursache:
    // 401 falscher Schlüssel, 400 zu große Vorlage, 429 zu viele Anfragen,
    // 529 überlastet.
    const status = (fehler as { status?: number }).status;
    const meldung = (fehler as Error).message ?? String(fehler);
    console.error('Aufruf der Erkennung fehlgeschlagen', status, meldung);

    if (status === 401 || status === 403) {
      throw new ExtraktionsFehler(
        'Die Erkennung lehnt den Zugang ab. Der API-Schlüssel ist ungültig oder ' +
          'wurde widerrufen.',
      );
    }
    if (status === 400) {
      throw new ExtraktionsFehler(
        `Die Erkennung hat die Anfrage abgelehnt: ${meldung}`,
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
    throw new ExtraktionsFehler(`Die Erkennung antwortete mit einem Fehler: ${meldung}`);
  }

  if (antwort.stop_reason === 'refusal') {
    throw new ExtraktionsFehler(
      'Die Vorlage wurde abgelehnt. Bitte prüfen, ob es sich um ein Kochrezept handelt.',
    );
  }
  if (antwort.stop_reason === 'max_tokens') {
    throw new ExtraktionsFehler(
      'Das Rezept ist zu lang für einen Durchgang und wurde abgeschnitten. ' +
        'Bitte die Vorlage aufteilen.',
    );
  }

  // Bei erzwungenem Ausgabeformat steht das JSON im ersten Textblock. Andere
  // Blocktypen (etwa Thinking) werden übersprungen.
  const text = antwort.content.find((block) => block.type === 'text')?.text;
  if (!text) {
    throw new ExtraktionsFehler('Die Antwort enthielt kein Rezept.');
  }

  let rezept: ErkanntesRezept;
  try {
    rezept = JSON.parse(text) as ErkanntesRezept;
  } catch (fehler) {
    throw new ExtraktionsFehler(`Die Antwort war kein gültiges JSON: ${(fehler as Error).message}`);
  }

  return {
    rezept,
    pruefung: pruefeRezept(rezept),
    verbrauch: {
      eingabeTokens: antwort.usage.input_tokens,
      ausgabeTokens: antwort.usage.output_tokens,
    },
    bildvorschlag,
    quellenhinweis,
  };
}
