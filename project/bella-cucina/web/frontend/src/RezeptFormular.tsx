/**
 * Formular für ein Rezept – für den Import geprüfter Erkennungsergebnisse und für
 * das Bearbeiten bestehender Rezepte.
 *
 * Beide Fälle brauchen dieselben Felder und dieselben Prüfungen; nur die Aktion am
 * Ende unterscheidet sich. Deshalb eine Komponente statt zwei ähnlicher.
 */

import { useState } from 'react';
import { SCHWIERIGKEITEN, type ErkanntesRezept } from '../../shared/rezept-schema.ts';
import { ordneZutatenZu, pruefeErneut } from './import-endpunkt.ts';
import { speichereEigeneKategorie } from './rezepte.ts';

/** Textfeld für eine Liste von Zeilen – eine Zeile je Eintrag. */
function ZeilenFeld({
  wert,
  onChange,
  zeilen = 6,
}: {
  wert: string[];
  onChange: (neu: string[]) => void;
  zeilen?: number;
}) {
  return (
    <textarea
      rows={zeilen}
      value={wert.join('\n')}
      onChange={(e) => onChange(e.target.value.split('\n'))}
    />
  );
}

export interface FormularErgebnis {
  rezept: ErkanntesRezept;
  bild?: File;
}

export default function RezeptFormular({
  ausgangswert,
  bekannteKategorien,
  vorhandenesBild,
  bildvorschlag,
  kopfzeile,
  knopfText,
  onSpeichern,
}: {
  ausgangswert: ErkanntesRezept;
  bekannteKategorien: string[];
  /** Bereits gespeichertes Bild – wird als Vorschau gezeigt, bleibt ohne Änderung erhalten. */
  vorhandenesBild?: string;
  /** Beim Import mitgeladenes Bild der Quellseite. */
  bildvorschlag?: File;
  kopfzeile?: React.ReactNode;
  knopfText: string;
  onSpeichern: (ergebnis: FormularErgebnis) => Promise<void>;
}) {
  const [rezept, setRezept] = useState<ErkanntesRezept>(ausgangswert);
  const [bild, setBild] = useState<File | undefined>(bildvorschlag);
  const [laeuft, setLaeuft] = useState(false);
  const [fehler, setFehler] = useState('');

  const [neueKategorie, setNeueKategorie] = useState('');
  const [dynamischeKategorien, setDynamischeKategorien] = useState<string[]>(bekannteKategorien);

  const pruefung = pruefeErneut(rezept);

  function aendere<S extends keyof ErkanntesRezept>(feld: S, wert: ErkanntesRezept[S]) {
    setRezept({ ...rezept, [feld]: wert });
  }

  function kategorieHinzufuegen() {
    const name = neueKategorie.trim();
    if (!name) return;

    const existiertBereits = dynamischeKategorien.find(
      (k) => k.toLowerCase() === name.toLowerCase(),
    );

    if (existiertBereits) {
      // Nur markieren, wenn noch nicht markiert.
      if (!rezept.kategorien.includes(existiertBereits)) {
        aendere('kategorien', [...rezept.kategorien, existiertBereits]);
      }
    } else {
      // Neue Kategorie hinzufügen und markieren.
      setDynamischeKategorien([...dynamischeKategorien, name].sort((a, b) => a.localeCompare(b, 'de')));
      aendere('kategorien', [...rezept.kategorien, name]);
      // Dauerhaft speichern (Firestore oder lokal).
      void speichereEigeneKategorie(name);
    }
    setNeueKategorie('');
  }

  // Vorschlag der Erkennung für die Schritt-Zuordnung. Wird angezeigt, nicht
  // angewandt: übernommen wird erst auf Klick.
  const [vorschlag, setVorschlag] = useState<
    { zubereitungZutaten: { zutaten: string[] }[]; kosten: string } | null
  >(null);
  const [ordnetZu, setOrdnetZu] = useState(false);
  const [zuordnungsfehler, setZuordnungsfehler] = useState('');

  /**
   * Lässt die Zuordnung von der Erkennung prüfen.
   *
   * Kostet Geld, deshalb ein Aufruf je Klick und nie automatisch. Das Ergebnis wird
   * als Vorschlag gezeigt; gespeichert wird nichts, bevor das Formular abgeschickt
   * wird.
   */
  async function zuordnungPruefenLassen() {
    setZuordnungsfehler('');
    setOrdnetZu(true);
    try {
      const ergebnis = await ordneZutatenZu({
        name: rezept.name,
        zutaten: alleZutaten,
        zubereitung: rezept.zubereitung,
      });
      // Grobe Kostenangabe nach den Preisen von Claude Opus 5: 5 $ je Million
      // Eingabe-, 25 $ je Million Ausgabetoken.
      const dollar =
        (ergebnis.verbrauch.eingabeTokens * 5 + ergebnis.verbrauch.ausgabeTokens * 25) / 1_000_000;
      setVorschlag({
        zubereitungZutaten: ergebnis.zubereitungZutaten,
        kosten: dollar < 0.01 ? 'unter 1 Cent' : `etwa ${(dollar * 100).toFixed(0)} Cent`,
      });
    } catch (f) {
      setZuordnungsfehler((f as Error).message);
    } finally {
      setOrdnetZu(false);
    }
  }

  /** Übernimmt den Vorschlag in das Formular. Gespeichert wird erst beim Absenden. */
  function vorschlagUebernehmen() {
    if (!vorschlag) return;
    aendere('zubereitungZutaten', vorschlag.zubereitungZutaten);
    setVorschlag(null);
  }

  /** Alle Zutaten des Rezepts, flach – die Auswahl für die Schritte. */
  const alleZutaten = rezept.zutatenGruppiert.flatMap((gruppe) => gruppe.zutaten);

  /** In wie vielen Schritten steht diese Zutat? */
  function zaehleZuordnungen(zutat: string): number {
    return rezept.zubereitungZutaten.filter((s) => s.zutaten.includes(zutat)).length;
  }

  /**
   * Zutaten, die in keinem Schritt vorkommen.
   *
   * Kein Fehler – eine Beilage oder Deko braucht keinen eigenen Schritt. Aber es ist
   * der häufigste Grund, warum im Kochmodus etwas fehlt, deshalb steht es sichtbar da.
   */
  const nirgendsZugeordnet = alleZutaten.filter((z) => zaehleZuordnungen(z) === 0);

  /** Ordnet eine Zutat einem Schritt zu oder nimmt sie wieder heraus. */
  function schalteZutat(schrittIndex: number, zutat: string) {
    const neu = rezept.zubereitungZutaten.map((eintrag, i) => {
      if (i !== schrittIndex) return eintrag;
      const drin = eintrag.zutaten.includes(zutat);
      return {
        zutaten: drin
          ? eintrag.zutaten.filter((z) => z !== zutat)
          : // In der Reihenfolge der Zutatenliste halten, nicht in Klickreihenfolge -
            // im Kochmodus liest sich das wie die Liste oben.
            alleZutaten.filter((z) => eintrag.zutaten.includes(z) || z === zutat),
      };
    });
    aendere('zubereitungZutaten', neu);
  }

  /** Hält Schritte und ihre Zutatenzuordnung in gleicher Länge. */
  function setzeSchritte(schritte: string[]) {
    const zuordnung = [...rezept.zubereitungZutaten];
    while (zuordnung.length < schritte.length) zuordnung.push({ zutaten: [] });
    setRezept({
      ...rezept,
      zubereitung: schritte,
      zubereitungZutaten: zuordnung.slice(0, schritte.length),
    });
  }

  async function speichern() {
    setFehler('');
    setLaeuft(true);
    try {
      await onSpeichern({ rezept, bild });
    } catch (f) {
      setFehler(`Speichern fehlgeschlagen: ${(f as Error).message}`);
    } finally {
      setLaeuft(false);
    }
  }

  return (
    <div className="pruefung">
      {kopfzeile}

      {pruefung.fehler.map((f, i) => (
        <p className="fehler" key={i}>
          {f}
        </p>
      ))}
      {pruefung.warnungen.map((w, i) => (
        <p className="warnung" key={i}>
          {w}
        </p>
      ))}

      <label>
        Name
        <input value={rezept.name} onChange={(e) => aendere('name', e.target.value)} />
      </label>

      <div className="dreispalt">
        <label>
          Menge
          <span className="hinweis">Portionen, Stücke oder Gläser – je nach Rezept</span>
          <input
            type="number"
            min={1}
            value={rezept.portionen}
            onChange={(e) => aendere('portionen', Number(e.target.value) || 1)}
          />
        </label>
        <label>
          Zeit
          <input
            value={rezept.zeit}
            placeholder="30 Min."
            onChange={(e) => aendere('zeit', e.target.value)}
          />
        </label>
        <label>
          Stufe
          <select
            value={rezept.schwierigkeit}
            onChange={(e) => aendere('schwierigkeit', e.target.value)}
          >
            <option value="">— keine Angabe —</option>
            {SCHWIERIGKEITEN.map((s) => (
              <option key={s} value={s}>
                {s}
              </option>
            ))}
          </select>
        </label>
      </div>

      <fieldset>
        <legend>Kategorien</legend>
        <p className="hinweis">
          Danach wird in der App gefiltert. Mehrere sind erlaubt, im Zweifel weniger.
        </p>
        <div className="kategorie-wahl">
          {dynamischeKategorien.map((kategorie) => (
            <label key={kategorie} className="ankreuz">
              <input
                type="checkbox"
                checked={rezept.kategorien.includes(kategorie)}
                onChange={(e) =>
                  aendere(
                    'kategorien',
                    e.target.checked
                      ? [...rezept.kategorien, kategorie]
                      : rezept.kategorien.filter((k) => k !== kategorie),
                  )
                }
              />
              {kategorie}
            </label>
          ))}
        </div>
        <div className="neue-kategorie">
          <input
            placeholder="Neue Kategorie…"
            value={neueKategorie}
            onChange={(e) => setNeueKategorie(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault();
                kategorieHinzufuegen();
              }
            }}
          />
          <button type="button" className="nebenknopf" onClick={kategorieHinzufuegen}>
            Hinzufügen
          </button>
        </div>
      </fieldset>

      <fieldset>
        <legend>Zutaten</legend>
        <p className="hinweis">
          Eine Zutat je Zeile, mit Menge und Einheit: „500 g Hackfleisch". Der Gruppenname
          („Für den Teig") ist optional – ohne ihn erscheint die Liste ungeteilt.
        </p>
        {rezept.zutatenGruppiert.map((gruppe, index) => (
          <div key={index} className="gruppe">
            <input
              placeholder="Gruppenname (leer lassen, wenn ungruppiert)"
              value={gruppe.gruppe}
              onChange={(e) => {
                const neu = [...rezept.zutatenGruppiert];
                neu[index] = { ...gruppe, gruppe: e.target.value };
                aendere('zutatenGruppiert', neu);
              }}
            />
            <ZeilenFeld
              wert={gruppe.zutaten}
              zeilen={Math.max(3, gruppe.zutaten.length)}
              onChange={(zeilen) => {
                const neu = [...rezept.zutatenGruppiert];
                neu[index] = { ...gruppe, zutaten: zeilen.filter((z) => z.trim()) };
                aendere('zutatenGruppiert', neu);
              }}
            />
            {rezept.zutatenGruppiert.length > 1 && (
              <button
                type="button"
                className="nebenknopf"
                onClick={() =>
                  aendere(
                    'zutatenGruppiert',
                    rezept.zutatenGruppiert.filter((_, i) => i !== index),
                  )
                }
              >
                Gruppe entfernen
              </button>
            )}
          </div>
        ))}
        <button
          type="button"
          className="nebenknopf"
          onClick={() =>
            aendere('zutatenGruppiert', [...rezept.zutatenGruppiert, { gruppe: '', zutaten: [] }])
          }
        >
          Gruppe hinzufügen
        </button>
      </fieldset>

      <fieldset>
        <legend>Zubereitung</legend>
        <p className="hinweis">
          Unter jedem Schritt stehen alle Zutaten des Rezepts zum Anklicken. Angeklickt
          heißt: <em>wird in diesem Schritt verarbeitet</em> – die App hebt sie dann im
          Kochmodus hervor. Eine Zutat darf in mehreren Schritten stehen, wenn sie
          wirklich mehrfach gebraucht wird; steht sie versehentlich doppelt, sieht es beim
          Kochen nach der doppelten Menge aus.
        </p>
        {nirgendsZugeordnet.length > 0 && (
          <p className="warnung">
            Noch keinem Schritt zugeordnet: {nirgendsZugeordnet.join(' · ')}
          </p>
        )}

        <div className="zuordnung-pruefen">
          <button
            type="button"
            className="nebenknopf"
            onClick={() => void zuordnungPruefenLassen()}
            disabled={ordnetZu || alleZutaten.length === 0 || rezept.zubereitung.length === 0}
          >
            {ordnetZu ? 'Wird geprüft…' : 'Zuordnung von der Erkennung prüfen lassen'}
          </button>
          <span className="hinweis">
            Kostet je Aufruf etwa 1 bis 2 Cent. Das Ergebnis wird als Vorschlag gezeigt –
            gespeichert wird nichts, bevor du unten speicherst.
          </span>
        </div>

        {zuordnungsfehler && <p className="fehler">{zuordnungsfehler}</p>}

        {vorschlag && (
          <div className="vorschlag">
            <h4>Vorschlag der Erkennung ({vorschlag.kosten})</h4>
            <ol>
              {rezept.zubereitung.map((schritt, index) => {
                const neuZ = vorschlag.zubereitungZutaten[index]?.zutaten ?? [];
                const altZ = rezept.zubereitungZutaten[index]?.zutaten ?? [];
                const gleich =
                  neuZ.length === altZ.length && neuZ.every((z) => altZ.includes(z));
                return (
                  <li key={index} className={gleich ? 'unveraendert' : ''}>
                    <span className="schritt-anriss">{schritt.slice(0, 70)}…</span>
                    {gleich ? (
                      <span className="hinweis"> unverändert</span>
                    ) : (
                      <>
                        <div className="vorher-nachher">
                          <span className="weg">{altZ.join(' · ') || '(nichts)'}</span>
                          <span className="hin">{neuZ.join(' · ') || '(nichts)'}</span>
                        </div>
                      </>
                    )}
                  </li>
                );
              })}
            </ol>
            <div className="karte-aktionen">
              <button type="button" onClick={vorschlagUebernehmen}>
                Vorschlag übernehmen
              </button>
              <button type="button" className="nebenknopf" onClick={() => setVorschlag(null)}>
                Verwerfen
              </button>
            </div>
          </div>
        )}
        {rezept.zubereitung.map((schritt, index) => (
          <div key={index} className="schritt">
            <span className="nummer">{index + 1}</span>
            <div>
              <textarea
                rows={3}
                value={schritt}
                onChange={(e) => {
                  const neu = [...rezept.zubereitung];
                  neu[index] = e.target.value;
                  aendere('zubereitung', neu);
                }}
              />

              <div className="zutatenwahl">
                {alleZutaten.length === 0 ? (
                  <span className="hinweis">Erst Zutaten eintragen, dann zuordnen.</span>
                ) : (
                  alleZutaten.map((zutat) => {
                    const gewaehlt = (rezept.zubereitungZutaten[index]?.zutaten ?? []).includes(zutat);
                    const auchAnderswo = zaehleZuordnungen(zutat) > 1;
                    return (
                      <button
                        type="button"
                        key={zutat}
                        className={
                          'zutatenmarke' +
                          (gewaehlt ? ' gewaehlt' : '') +
                          (gewaehlt && auchAnderswo ? ' mehrfach' : '')
                        }
                        aria-pressed={gewaehlt}
                        title={
                          gewaehlt && auchAnderswo
                            ? `Steht in ${zaehleZuordnungen(zutat)} Schritten – nur richtig, wenn wirklich mehrfach gebraucht`
                            : undefined
                        }
                        onClick={() => schalteZutat(index, zutat)}
                      >
                        {zutat}
                      </button>
                    );
                  })
                )}
              </div>

              <button
                type="button"
                className="nebenknopf"
                onClick={() => {
                  setzeSchritte(rezept.zubereitung.filter((_, i) => i !== index));
                  aendere(
                    'zubereitungZutaten',
                    rezept.zubereitungZutaten.filter((_, i) => i !== index),
                  );
                }}
              >
                Schritt entfernen
              </button>
            </div>
          </div>
        ))}
        <button
          type="button"
          className="nebenknopf"
          onClick={() => setzeSchritte([...rezept.zubereitung, ''])}
        >
          Schritt hinzufügen
        </button>
      </fieldset>

      <label>
        Tipps
        <span className="hinweis">
          Hinweise zum Gelingen, Varianten, Hinweise zur Form. Erscheint in der App unter der
          Zubereitung.
        </span>
        <textarea
          rows={3}
          value={rezept.tipps}
          onChange={(e) => aendere('tipps', e.target.value)}
        />
      </label>

      <label>
        Bild
        {bild ? (
          <>
            <img className="bildvorschau" src={URL.createObjectURL(bild)} alt="" />
            <button type="button" className="nebenknopf" onClick={() => setBild(undefined)}>
              Neues Bild verwerfen
            </button>
          </>
        ) : (
          vorhandenesBild && (
            <>
              <img className="bildvorschau" src={vorhandenesBild} alt="" />
              <span className="hinweis">
                Gespeichertes Bild. Es bleibt erhalten, solange kein neues gewählt wird.
              </span>
            </>
          )
        )}
        <input
          type="file"
          accept="image/*"
          onChange={(e) => setBild(e.target.files?.[0] ?? undefined)}
        />
      </label>

      {fehler && <p className="fehler">{fehler}</p>}

      <button onClick={() => void speichern()} disabled={!pruefung.gueltig || laeuft}>
        {laeuft ? 'Wird gespeichert…' : knopfText}
      </button>
      {!pruefung.gueltig && (
        <p className="hinweis">Erst die oben genannten Fehler beheben, dann speichern.</p>
      )}
    </div>
  );
}
