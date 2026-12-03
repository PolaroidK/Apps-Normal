/**
 * Das Rezeptformat, das der Import-Endpunkt zurückgibt.
 *
 * Dieses Schema ist die ausführbare Fassung von
 * project/bella-cucina/docs/DATENFORMAT.md. Es wird der Rezepterkennung als erzwungenes Ausgabeformat
 * übergeben und dient dem Frontend als Grundlage für das Prüfformular.
 *
 * Änderungen hier müssen mit `project/bella-cucina/docs/DATENFORMAT.md` und `StandardKategorien` in
 * `Constants.kt` der Android-App abgeglichen werden.
 */

/**
 * Kategorien in der Schreibweise, in der sie im Rezeptbestand tatsächlich stehen.
 *
 * Diese Werte sind aus dem Firestore-Bestand ausgelesen, nicht aus einer
 * Vorlage abgeleitet. Zwei Fallen dabei:
 *
 * 1. `ErlaubteKategorien` in `Constants.kt` ist eine **Filterliste in
 *    Kleinschreibung** – die App prüft mit `it.lowercase() in ErlaubteKategorien`.
 *    Gespeichert und angezeigt wird dagegen Title Case. Eine kleingeschriebene
 *    Kategorie würde angezeigt, in der Kategorieübersicht aber als **zweiter
 *    Eintrag** neben der bestehenden erscheinen.
 * 2. Die Filterliste enthält Kurz- **und** Langformen (`gebäck` und
 *    `gebäck / kuchen`). Der Bestand verwendet durchgängig die **Kurzformen**
 *    (`Gebäck`, `Dessert`, `Sandwich`, `Suppen`); die Langformen stammen aus der
 *    alten, gebündelten SQLite-Datenbank und aus den Erfassungsvorlagen. Wer die
 *    Langform schreibt, erzeugt eine zweite Kategorie neben der gelebten.
 *
 * Diese Liste ist deshalb nur der Rückfall. Der Client soll die im Bestand
 * vorhandenen Kategorien mitschicken (`bekannteKategorien`), damit die Erkennung
 * der tatsächlichen Schreibweise folgt – auch nach einer Umbenennung.
 */
export const STANDARD_KATEGORIEN = [
  'Airfryer',
  'Aufläufe',
  'Beilagen',
  'Dessert',
  'Fleisch',
  'Frühstück',
  'Gebäck',
  'Glutenfrei',
  'Marinaden',
  'Marmelade',
  'Mocktails',
  'Pasta',
  'Salate',
  'Sandwich',
  'Saucen',
  'Suppen',
  'Thermomix',
] as const;

/** Schwierigkeitsstufen, wie sie im Bestand vorkommen. */
export const SCHWIERIGKEITEN = ['Einfach', 'Mittel', 'Schwer'] as const;

export type Kategorie = string;

export interface Zutatengruppe {
  /** Überschrift der Gruppe, z. B. "Für die Béchamel". Leer, wenn ungruppiert. */
  gruppe: string;
  zutaten: string[];
}

/**
 * Ein Zubereitungsschritt mit den darin verarbeiteten Zutaten.
 *
 * Die Objektform entspricht dem Bestand: dort steht `zubereitungZutaten` als
 * Liste von `{ zutaten: [...] }`. Die App liest zwar auch verschachtelte Arrays,
 * aber geschrieben wird die Objektform.
 */
export interface SchrittZutaten {
  zutaten: string[];
}

export interface ErkanntesRezept {
  name: string;
  kategorien: Kategorie[];
  portionen: number;
  zeit: string;
  schwierigkeit: string;
  zutatenGruppiert: Zutatengruppe[];
  zubereitung: string[];
  /** Je Zubereitungsschritt die darin verwendeten Zutaten. Gleiche Länge wie `zubereitung`. */
  zubereitungZutaten: SchrittZutaten[];
  tipps: string;
}

/**
 * Zieht die Gruppen zu einer flachen Zutatenliste zusammen.
 *
 * Der Bestand führt **beide** Felder: `zutatenGruppiert` mit den Gruppen und
 * `zutaten` als flache Liste. Die App bevorzugt beim Lesen `zutatenGruppiert`,
 * aber ein Rezept ohne `zutaten` weicht vom Bestand ab – wer schreibt, setzt
 * deshalb beide Felder.
 */
export function flacheZutaten(gruppen: readonly Zutatengruppe[]): string[] {
  return gruppen.flatMap((gruppe) => gruppe.zutaten);
}

/**
 * Baut das JSON-Schema für die strukturierte Ausgabe.
 *
 * Bewusste Festlegungen:
 * - `id` fehlt: die vergibt der schreibende Client per Firestore-Transaktion,
 *   niemals die Erkennung.
 * - `imageUrl` fehlt: Bilder lädt der Client nach Firebase Storage.
 * - `kategorien` und `schwierigkeit` sind `enum`: abweichende Schreibweisen
 *   können so nicht entstehen, und damit auch keine Doppeleinträge in der
 *   Kategorieübersicht der App.
 * - Alle Felder sind `required`; nicht Vorhandenes wird als leerer Wert geliefert.
 *
 * @param kategorien Die im Bestand vorhandenen Kategorien in ihrer echten
 *   Schreibweise. Leer oder nicht angegeben heißt: Rückfall auf
 *   `STANDARD_KATEGORIEN`.
 */
export function baueRezeptSchema(kategorien?: readonly string[]) {
  const auswahl = kategorien?.length ? [...kategorien] : [...STANDARD_KATEGORIEN];

  return {
  type: 'object',
  properties: {
    name: {
      type: 'string',
      description: 'Name des Rezepts, ohne Zusätze wie "Rezept für".',
    },
    kategorien: {
      type: 'array',
      description: 'Passende Kategorien, ausschließlich aus der vorgegebenen Auswahl.',
      items: { type: 'string', enum: auswahl },
    },
    portionen: {
      type: 'integer',
      description: 'Anzahl Portionen. 1, wenn die Vorlage keine Angabe macht.',
    },
    zeit: {
      type: 'string',
      description:
        'Zeitangabe in der Schreibweise des Bestands: "30 Min.", "1 Std.", ' +
        '"2 Std. 15 Min." – Einheit groß und mit Punkt. Leer, wenn die Vorlage ' +
        'keine Angabe macht.',
    },
    schwierigkeit: {
      type: 'string',
      description:
        'Schwierigkeit. Nennt die Vorlage keine, aus der Zubereitung einschätzen – ' +
        'die meisten Alltagsrezepte sind "Einfach". Leer nur, wenn sich nichts ' +
        'ableiten lässt.',
      enum: ['', ...SCHWIERIGKEITEN],
    },
    zutatenGruppiert: {
      type: 'array',
      description:
        'Zutaten in der Reihenfolge der Vorlage. Bei ungruppierten Rezepten genau ein ' +
        'Eintrag mit leerem Gruppennamen.',
      items: {
        type: 'object',
        properties: {
          gruppe: {
            type: 'string',
            description:
              'Überschrift der Gruppe, z. B. "Für den Teig". Leerer Text, wenn das Rezept ' +
              'keine Gruppen kennt.',
          },
          zutaten: {
            type: 'array',
            description: 'Je Eintrag eine Zutat mit Menge und Einheit, z. B. "500 g Hackfleisch".',
            items: { type: 'string' },
          },
        },
        required: ['gruppe', 'zutaten'],
        additionalProperties: false,
      },
    },
    zubereitung: {
      type: 'array',
      description: 'Ein Eintrag je Arbeitsschritt, ohne vorangestellte Nummerierung.',
      items: { type: 'string' },
    },
    zubereitungZutaten: {
      type: 'array',
      description:
        'Genau so viele Einträge wie "zubereitung" Schritte hat, in derselben Reihenfolge. ' +
        'Je Schritt die darin verwendeten Zutaten, exakt so geschrieben wie in ' +
        '"zutatenGruppiert". Leere Liste, wenn ein Schritt keine Zutat verwendet.',
      items: {
        type: 'object',
        properties: {
          zutaten: { type: 'array', items: { type: 'string' } },
        },
        required: ['zutaten'],
        additionalProperties: false,
      },
    },
    tipps: {
      type: 'string',
      description: 'Hinweise aus der Vorlage. Leerer Text, wenn keine vorhanden sind.',
    },
  },
  required: [
    'name',
    'kategorien',
    'portionen',
    'zeit',
    'schwierigkeit',
    'zutatenGruppiert',
    'zubereitung',
    'zubereitungZutaten',
    'tipps',
  ],
  additionalProperties: false,
  } as const;
}

/** Interner Marker der Android-App für Gruppenüberschriften. Darf nicht in Nutzertexten stehen. */
export const GRUPPEN_MARKER = '[[GRUPPE]] ';

export interface Pruefergebnis {
  gueltig: boolean;
  fehler: string[];
  warnungen: string[];
}

/**
 * Prüft ein erkanntes Rezept auf die Regeln, die das Schema nicht ausdrücken kann.
 *
 * Das Schema erzwingt die Form, nicht die Stimmigkeit. Insbesondere kann es nicht
 * ausdrücken, dass `zubereitungZutaten` genauso lang sein muss wie `zubereitung`.
 */
export function pruefeRezept(rezept: ErkanntesRezept): Pruefergebnis {
  const fehler: string[] = [];
  const warnungen: string[] = [];

  if (!rezept.name?.trim()) {
    fehler.push('Der Rezeptname fehlt.');
  }
  if (!rezept.zubereitung?.length) {
    fehler.push('Es wurden keine Zubereitungsschritte erkannt.');
  }
  if (!rezept.kategorien?.length) {
    fehler.push('Es wurde keine Kategorie erkannt.');
  }

  const alleZutaten = flacheZutaten(rezept.zutatenGruppiert ?? []);
  if (!alleZutaten.length) {
    fehler.push('Es wurden keine Zutaten erkannt.');
  }
  if (alleZutaten.some((z) => z.startsWith(GRUPPEN_MARKER))) {
    fehler.push(`Zutaten dürfen den internen Marker "${GRUPPEN_MARKER}" nicht enthalten.`);
  }

  const schritte = rezept.zubereitung?.length ?? 0;
  const zuordnungen = rezept.zubereitungZutaten?.length ?? 0;
  if (zuordnungen !== schritte) {
    fehler.push(
      `"zubereitungZutaten" hat ${zuordnungen} Einträge, "zubereitung" aber ${schritte} ` +
        'Schritte. Die Reihenfolge muss übereinstimmen, sonst hebt der Kochmodus die ' +
        'falschen Zutaten hervor.',
    );
  }

  // Zutatentexte, die in keinem Schritt auf eine bekannte Zutat zeigen, sind
  // keine Fehler – die App vergleicht per Text und toleriert Abweichungen. Sie
  // deuten aber auf eine unsaubere Zuordnung hin und gehören ins Prüfformular.
  const bekannt = new Set(alleZutaten);
  for (const [index, schritt] of (rezept.zubereitungZutaten ?? []).entries()) {
    for (const zutat of schritt?.zutaten ?? []) {
      if (!bekannt.has(zutat)) {
        warnungen.push(
          `Schritt ${index + 1} nennt "${zutat}", was nicht wörtlich in der Zutatenliste steht.`,
        );
      }
    }
  }

  return { gueltig: fehler.length === 0, fehler, warnungen };
}
