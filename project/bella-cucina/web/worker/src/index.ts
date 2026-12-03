/**
 * Import-Endpunkt für Bella Cucina.
 *
 * Nimmt eine Rezeptvorlage an, gibt ein strukturiertes Rezept zurück und schreibt
 * bewusst nicht nach Firestore – das tut der Client nach menschlicher Prüfung.
 *
 * POST /import    – Rezept aus einer Vorlage erkennen
 * POST /zuordnung – Zutaten eines vorhandenen Rezepts seinen Schritten zuordnen
 *   Authorization: Bearer <Firebase-ID-Token>
 *   { "typ": "pdf" | "bild" | "text", "inhalt": "<base64 oder Text>", "medientyp"?: "image/jpeg" }
 */

import { AuthFehler, darfImportieren, pruefeAufrufer } from './auth.ts';
import { ExtraktionsFehler, extrahiereRezept, type Quelle } from './extrahieren.ts';
import { leseZuordnungsanfrage, ordneZu } from './zuordnung.ts';

export interface Env {
  /** Secret: `npx wrangler secret put ANTHROPIC_API_KEY` */
  ANTHROPIC_API_KEY: string;
  /** Variable in wrangler.toml */
  FIREBASE_PROJEKT_ID: string;
  /** Secret: kommagetrennte Firebase-uids, die importieren dürfen */
  ERLAUBTE_UIDS: string;
  /**
   * Variable in wrangler.toml: erlaubte Web-Herkünfte für CORS, kommagetrennt.
   * Nötig sind die veröffentlichte WebApp und die lokale Entwicklungsadresse.
   */
  ERLAUBTE_HERKUNFT: string;
}

/** 8 MB Base64 entsprechen etwa 6 MB Datei – reichlich für ein Rezept-PDF. */
const MAX_INHALT_ZEICHEN = 8 * 1024 * 1024;

/**
 * Spiegelt die Herkunft der Anfrage zurück, wenn sie erlaubt ist.
 *
 * Ein einzelner fester Wert würde entweder die veröffentlichte WebApp oder die
 * lokale Entwicklung ausschließen; ein pauschales "*" wäre zu weit. Die
 * Android-App braucht die Kopfzeilen nicht – sie unterliegt keiner CORS-Prüfung.
 */
function corsHeader(request: Request, env: Env): Record<string, string> {
  const erlaubt = (env.ERLAUBTE_HERKUNFT ?? '')
    .split(',')
    .map((eintrag) => eintrag.trim())
    .filter(Boolean);
  const herkunft = request.headers.get('Origin') ?? '';

  return {
    ...(erlaubt.includes(herkunft) ? { 'Access-Control-Allow-Origin': herkunft } : {}),
    Vary: 'Origin',
    'Access-Control-Allow-Methods': 'POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Authorization, Content-Type',
    'Access-Control-Max-Age': '86400',
  };
}

function antwort(daten: unknown, status: number, request: Request, env: Env): Response {
  return new Response(JSON.stringify(daten), {
    status,
    headers: { 'Content-Type': 'application/json; charset=utf-8', ...corsHeader(request, env) },
  });
}

function fehlerAntwort(meldung: string, status: number, request: Request, env: Env): Response {
  return antwort({ fehler: meldung }, status, request, env);
}

function leseQuelle(rohdaten: unknown): Quelle {
  if (typeof rohdaten !== 'object' || rohdaten === null) {
    throw new ExtraktionsFehler('Der Anfragekörper muss ein JSON-Objekt sein.');
  }
  const { typ, inhalt, medientyp, bekannteKategorien } = rohdaten as Record<string, unknown>;

  if (typ !== 'pdf' && typ !== 'bild' && typ !== 'text' && typ !== 'url') {
    throw new ExtraktionsFehler(
      'Das Feld "typ" muss "pdf", "bild", "text" oder "url" sein. Word-Dateien ' +
        'werden im Client zu Text ausgelesen und als "text" gesendet.',
    );
  }
  if (typeof inhalt !== 'string' || !inhalt.trim()) {
    throw new ExtraktionsFehler('Das Feld "inhalt" fehlt oder ist leer.');
  }
  if (inhalt.length > MAX_INHALT_ZEICHEN) {
    throw new ExtraktionsFehler(
      `Die Vorlage ist zu groß (${Math.round(inhalt.length / 1024 / 1024)} MB). ` +
        `Erlaubt sind bis zu ${MAX_INHALT_ZEICHEN / 1024 / 1024} MB.`,
    );
  }
  if (medientyp !== undefined && typeof medientyp !== 'string') {
    throw new ExtraktionsFehler('Das Feld "medientyp" muss ein Text sein.');
  }

  let kategorien: string[] | undefined;
  if (bekannteKategorien !== undefined) {
    if (
      !Array.isArray(bekannteKategorien) ||
      bekannteKategorien.some((eintrag) => typeof eintrag !== 'string')
    ) {
      throw new ExtraktionsFehler('Das Feld "bekannteKategorien" muss eine Liste von Texten sein.');
    }
    kategorien = bekannteKategorien as string[];
  }

  return {
    typ,
    inhalt,
    medientyp: medientyp as string | undefined,
    bekannteKategorien: kategorien,
  };
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: corsHeader(request, env) });
    }

    const pfad = new URL(request.url).pathname;
    if (pfad !== '/import' && pfad !== '/zuordnung') {
      return fehlerAntwort(
        'Unbekannter Pfad. Verfügbar sind POST /import und POST /zuordnung.',
        404,
        request,
        env,
      );
    }
    if (request.method !== 'POST') {
      return fehlerAntwort('Nur POST wird unterstützt.', 405, request, env);
    }

    // Ohne Projekt-ID ist keine Tokenprüfung möglich, deshalb muss dieser Fall
    // vor der Anmeldung abgefangen werden.
    if (!env.FIREBASE_PROJEKT_ID) {
      console.error('FIREBASE_PROJEKT_ID ist nicht gesetzt.');
      return fehlerAntwort('Das Token kann nicht bestätigt werden.', 401, request, env);
    }

    let aufrufer;
    try {
      aufrufer = await pruefeAufrufer(request, env.FIREBASE_PROJEKT_ID);
    } catch (fehler) {
      if (fehler instanceof AuthFehler) {
        return fehlerAntwort(fehler.message, 401, request, env);
      }
      throw fehler;
    }

    if (!darfImportieren(aufrufer, env.ERLAUBTE_UIDS ?? '')) {
      return fehlerAntwort('Dieses Konto darf keine Rezepte importieren.', 403, request, env);
    }

    // Erst ab hier ist der Aufrufer bekannt und berechtigt. Konfigurationsfehler
    // werden deshalb erst jetzt im Klartext gemeldet – ein unangemeldeter
    // Aufrufer erfährt nichts über den Zustand des Endpunkts.
    if (!env.ANTHROPIC_API_KEY) {
      return fehlerAntwort('Der Endpunkt ist nicht konfiguriert: ANTHROPIC_API_KEY fehlt.', 500, request, env);
    }

    // Zuordnung eines vorhandenen Rezepts: derselbe Zugang und dieselbe
    // Berechtigungsprüfung wie der Import, aber ein deutlich schmalerer Aufruf -
    // hinein gehen nur Zutaten und Schritte, heraus kommt nur die Zuordnung.
    if (pfad === '/zuordnung') {
      try {
        const anfrage = leseZuordnungsanfrage(await request.json());
        return antwort(await ordneZu(anfrage, env.ANTHROPIC_API_KEY), 200, request, env);
      } catch (fehler) {
        if (fehler instanceof ExtraktionsFehler) {
          return fehlerAntwort(fehler.message, 422, request, env);
        }
        const art = (fehler as Error)?.name ?? 'Fehler';
        console.error('Zuordnung fehlgeschlagen', art, (fehler as Error)?.message, fehler);
        return fehlerAntwort(
          `Die Zuordnung ist unerwartet fehlgeschlagen (${art}).`,
          502,
          request,
          env,
        );
      }
    }

    let quelle: Quelle;
    try {
      quelle = leseQuelle(await request.json());
    } catch (fehler) {
      const meldung =
        fehler instanceof ExtraktionsFehler
          ? fehler.message
          : `Der Anfragekörper ist kein gültiges JSON: ${(fehler as Error).message}`;
      return fehlerAntwort(meldung, 400, request, env);
    }

    try {
      const ergebnis = await extrahiereRezept(quelle, env.ANTHROPIC_API_KEY);
      return antwort(ergebnis, 200, request, env);
    } catch (fehler) {
      if (fehler instanceof ExtraktionsFehler) {
        return fehlerAntwort(fehler.message, 422, request, env);
      }
      // Unerwartete Fehler werden vollständig protokolliert. Nach außen geht nur
      // die Fehlerart, damit die Meldung verwertbar bleibt, ohne Interna zu zeigen.
      const art = (fehler as Error)?.name ?? 'Fehler';
      console.error('Rezepterkennung fehlgeschlagen', art, (fehler as Error)?.message, fehler);
      return fehlerAntwort(
        `Die Rezepterkennung ist unerwartet fehlgeschlagen (${art}). ` +
          'Die Ursache steht im Worker-Protokoll.',
        502,
        request,
        env,
      );
    }
  },
} satisfies ExportedHandler<Env>;
