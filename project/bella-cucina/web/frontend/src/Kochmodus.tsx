/**
 * Kochmodus – Schritt für Schritt durch ein Rezept.
 *
 * Nachbau von `ui/screens/KochmodusScreen.kt`: Kopfzeile mit Timer, eine Karte je
 * Schritt mit dem Block „Für diesen Schritt", Fortschrittspunkte, am Ende
 * „Fertig! Guten Appetit". Statt Wischgesten gibt es Knöpfe und die Pfeiltasten –
 * am Rechner ist das die naheliegende Bedienung.
 *
 * Die Zutaten je Schritt kommen aus dem gespeicherten Feld `zubereitungZutaten`.
 * Die App hat zusätzlich `StepIngredientMatcher`, der die Zuordnung errät, wenn das
 * Feld leer ist; hier gibt es nur einen einfachen Textabgleich als Rückfall. Das
 * genügt, weil neue Rezepte die Zuordnung mitbringen und sie sich im Browser
 * bearbeiten lässt.
 */

import { useCallback, useEffect, useRef, useState } from 'react';
import type { Rezept } from './rezepte.ts';
import { smartNorm } from './zutatenvergleich.ts';
import { zeitAusSchritt } from './kochzeit.ts';

/**
 * Zutaten für einen Schritt.
 *
 * Vorrang hat die gespeicherte Zuordnung. Fehlt sie, werden Zutaten genommen,
 * deren Bezeichnung im Schritttext vorkommt – deutlich einfacher als
 * `StepIngredientMatcher` in der App, aber besser als ein leerer Block.
 */
function zutatenFuerSchritt(rezept: Rezept, index: number): string[] {
  const gespeichert = rezept.zubereitungZutaten[index];
  if (gespeichert?.length) return gespeichert;

  const schritt = smartNorm(rezept.zubereitung[index] ?? '');
  if (!schritt) return [];
  return rezept.zutaten.filter((zutat) => {
    // Ohne Menge und Einheit vergleichen: im Schritt steht "Mehl", in der Liste
    // "500 g Mehl".
    const wörter = zutat
      .split(/\s+/)
      .filter((wort) => wort.length > 3 && !/^\d/.test(wort))
      .map(smartNorm)
      .filter(Boolean);
    return wörter.length > 0 && wörter.some((wort) => schritt.includes(wort));
  });
}

function alsUhrzeit(sekunden: number): string {
  const min = Math.floor(sekunden / 60);
  const sek = sekunden % 60;
  return `${String(min).padStart(2, '0')}:${String(sek).padStart(2, '0')}`;
}

/**
 * Kurzer Signalton am Ende des Timers.
 *
 * Über die Web Audio API erzeugt und nicht als Datei eingebunden: der Ton darf
 * nichts nachladen, weil die veröffentlichte Seite keine externen Quellen laden
 * darf – und eine mitgelieferte Klangdatei wäre größer als diese Funktion.
 */
function signalton() {
  try {
    const kontext = new AudioContext();
    const oszillator = kontext.createOscillator();
    const lautstaerke = kontext.createGain();
    oszillator.connect(lautstaerke);
    lautstaerke.connect(kontext.destination);
    oszillator.frequency.value = 880;
    lautstaerke.gain.setValueAtTime(0.25, kontext.currentTime);
    lautstaerke.gain.exponentialRampToValueAtTime(0.001, kontext.currentTime + 1.2);
    oszillator.start();
    oszillator.stop(kontext.currentTime + 1.2);
    oszillator.onended = () => void kontext.close();
  } catch {
    // Ohne Tonausgabe bleibt die Anzeige bei 00:00 stehen – kein Grund für einen
    // Fehler mitten im Kochen.
  }
}

export default function Kochmodus({
  rezept,
  onBeenden,
}: {
  rezept: Rezept;
  onBeenden: () => void;
}) {
  const [schritt, setSchritt] = useState(0);
  const [sekunden, setSekunden] = useState(0);
  const [laeuft, setLaeuft] = useState(false);
  const letzter = rezept.zubereitung.length - 1;
  const kopf = useRef<HTMLDivElement>(null);

  const weiter = useCallback(
    () => setSchritt((s) => Math.min(s + 1, letzter)),
    [letzter],
  );
  const zurueck = useCallback(() => setSchritt((s) => Math.max(s - 1, 0)), []);

  // Timer aus dem Schritttext vorbelegen, aber nicht starten – wie in der App.
  useEffect(() => {
    const zeit = zeitAusSchritt(rezept.zubereitung[schritt] ?? '');
    setSekunden(zeit);
    setLaeuft(false);
  }, [schritt, rezept.zubereitung]);

  useEffect(() => {
    if (!laeuft || sekunden <= 0) return;
    const uhr = window.setInterval(() => {
      setSekunden((s) => {
        if (s <= 1) {
          setLaeuft(false);
          signalton();
          return 0;
        }
        return s - 1;
      });
    }, 1000);
    return () => window.clearInterval(uhr);
  }, [laeuft, sekunden]);

  // Tastatur: Pfeile blättern, Escape beendet. Beim Kochen hat man selten die Maus
  // in der Hand.
  useEffect(() => {
    function taste(ereignis: KeyboardEvent) {
      if (ereignis.key === 'ArrowRight') weiter();
      else if (ereignis.key === 'ArrowLeft') zurueck();
      else if (ereignis.key === 'Escape') onBeenden();
      else return;
      ereignis.preventDefault();
    }
    window.addEventListener('keydown', taste);
    return () => window.removeEventListener('keydown', taste);
  }, [weiter, zurueck, onBeenden]);

  // Bei jedem Schritt nach oben – bei langen Schritten sonst mitten im Text.
  useEffect(() => {
    kopf.current?.scrollIntoView({ block: 'start' });
  }, [schritt]);

  const zutaten = zutatenFuerSchritt(rezept, schritt);

  return (
    <div className="kochmodus" role="dialog" aria-label={`Kochmodus ${rezept.name}`}>
      <div className="kochmodus-kopf" ref={kopf}>
        <button className="nebenknopf" onClick={onBeenden}>
          ✕ Beenden
        </button>
        <div>
          <strong>Kochmodus</strong>
          <span className="hinweis"> {rezept.name}</span>
        </div>
        <div className="kochmodus-timer">
          <span className="uhr">{alsUhrzeit(sekunden)}</span>
          <button
            className="nebenknopf"
            onClick={() => setLaeuft(!laeuft)}
            disabled={sekunden === 0}
            title={sekunden === 0 ? 'Erst eine Zeit einstellen' : undefined}
          >
            {laeuft ? 'Pause' : 'Start'}
          </button>
          <label className="hinweis">
            Minuten
            <input
              type="number"
              min={0}
              max={999}
              value={Math.floor(sekunden / 60)}
              onChange={(e) => {
                setSekunden(Math.max(0, Number(e.target.value) || 0) * 60 + (sekunden % 60));
                setLaeuft(false);
              }}
            />
          </label>
        </div>
      </div>

      <article className="schritt-karte">
        <p className="schritt-marke">SCHRITT {schritt + 1} VON {letzter + 1}</p>
        <p className="schritt-text">{rezept.zubereitung[schritt]}</p>

        {zutaten.length > 0 && (
          <div className="schritt-zutaten-block">
            <h4>Für diesen Schritt</h4>
            <ul>
              {zutaten.map((zutat, i) => (
                <li key={i}>{zutat}</li>
              ))}
            </ul>
          </div>
        )}
      </article>

      <div className="kochmodus-punkte" aria-hidden="true">
        {rezept.zubereitung.map((_, i) => (
          <span key={i} className={i === schritt ? 'punkt aktiv' : 'punkt'} />
        ))}
      </div>

      <div className="kochmodus-fuss">
        <button className="nebenknopf" onClick={zurueck} disabled={schritt === 0}>
          ← Zurück
        </button>
        {schritt === letzter ? (
          <button onClick={onBeenden}>Fertig! Guten Appetit</button>
        ) : (
          <button onClick={weiter}>Weiter →</button>
        )}
      </div>
    </div>
  );
}
