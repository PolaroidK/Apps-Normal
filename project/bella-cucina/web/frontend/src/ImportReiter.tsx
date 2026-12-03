import { useEffect, useState } from 'react';
import type { User } from 'firebase/auth';
import {
  alsDatei,
  erkenneRezept,
  speichereRezept,
  type Importergebnis,
  type Quellenart,
} from './import-endpunkt.ts';
import RezeptFormular from './RezeptFormular.tsx';
import { IMPORTEUR_UID } from './konto.ts';
import {
  erledigeVorschlag,
  ladeEigeneVorschlaege,
  ladeOffeneVorschlaege,
  lehneVorschlagAb,
  sendeVorschlag,
  zieheVorschlagZurueck,
  type Vorschlag,
} from './vorschlaege.ts';

export default function ImportReiter({
  bekannteKategorien,
  nutzer,
}: {
  bekannteKategorien: string[];
  nutzer: User | null;
}) {
  const [ergebnis, setErgebnis] = useState<Importergebnis | null>(null);
  const [laeuft, setLaeuft] = useState(false);
  const [fehler, setFehler] = useState('');
  const [gespeichert, setGespeichert] = useState<number | null>(null);
  const [rohtext, setRohtext] = useState('');
  const [adresse, setAdresse] = useState('');

  const istImporteur = nutzer?.uid === IMPORTEUR_UID;

  // Vorschläge-Modus
  const [v_name, setVName] = useState('');
  const [v_adresse, setVAdresse] = useState('');
  const [v_notiz, setVNotiz] = useState('');
  const [vorschlaege, setVorschlaege] = useState<Vorschlag[]>([]);
  const [v_laeuft, setVLaeuft] = useState(false);

  useEffect(() => {
    if (!nutzer) return;
    if (istImporteur) {
      ladeOffeneVorschlaege().then(setVorschlaege);
    } else {
      ladeEigeneVorschlaege().then(setVorschlaege);
    }
  }, [nutzer, istImporteur]);

  async function v_senden() {
    setFehler('');
    setVLaeuft(true);
    try {
      await sendeVorschlag({ name: v_name, adresse: v_adresse, notiz: v_notiz });
      setVName('');
      setVAdresse('');
      setVNotiz('');
      setVorschlaege(await ladeEigeneVorschlaege());
    } catch (f) {
      setFehler((f as Error).message);
    } finally {
      setVLaeuft(false);
    }
  }

  async function v_zurueckziehen(id: string) {
    if (!confirm('Vorschlag wirklich zurückziehen?')) return;
    await zieheVorschlagZurueck(id);
    setVorschlaege(await ladeEigeneVorschlaege());
  }

  async function v_erledigen(id: string) {
    await erledigeVorschlag(id);
    setVorschlaege(await ladeOffeneVorschlaege());
  }

  async function v_ablehnen(id: string) {
    if (!confirm('Vorschlag wirklich ablehnen?')) return;
    await lehneVorschlagAb(id);
    setVorschlaege(await ladeOffeneVorschlaege());
  }

  function v_laden(v: Vorschlag) {
    setAdresse(v.adresse);
    setRohtext(v.notiz);
    // Wir scrollen nicht automatisch, aber der Nutzer sieht es im Formular.
  }

  async function starte(quelle: Quellenart) {
    setFehler('');
    setGespeichert(null);
    setLaeuft(true);
    try {
      setErgebnis(await erkenneRezept(quelle, bekannteKategorien));
    } catch (f) {
      setFehler((f as Error).message);
    } finally {
      setLaeuft(false);
    }
  }

  function dateiGewaehlt(datei: File | undefined) {
    if (!datei) return;
    const istPdf = datei.type === 'application/pdf' || datei.name.toLowerCase().endsWith('.pdf');
    void starte(istPdf ? { typ: 'pdf', datei } : { typ: 'bild', datei });
  }

  if (gespeichert !== null) {
    return (
      <div className="erfolg">
        <p>Rezept gespeichert mit der Nummer {gespeichert}.</p>
        <button onClick={() => { setGespeichert(null); setErgebnis(null); setRohtext(''); setAdresse(''); }}>
          Nächstes Rezept
        </button>
      </div>
    );
  }

  if (ergebnis) {
    return (
      <>
        <button
          className="nebenknopf"
          onClick={() => {
            setErgebnis(null);
            setRohtext('');
            setAdresse('');
          }}
        >
          Verwerfen und neu beginnen
        </button>
        <RezeptFormular
          ausgangswert={ergebnis.rezept}
          bekannteKategorien={bekannteKategorien}
          bildvorschlag={ergebnis.bildvorschlag ? alsDatei(ergebnis.bildvorschlag) : undefined}
          knopfText="Prüfen abgeschlossen – speichern"
          kopfzeile={
            <p className="hinweis">
              Erkannt mit {ergebnis.verbrauch.eingabeTokens + ergebnis.verbrauch.ausgabeTokens}{' '}
              Tokens{ergebnis.quellenhinweis ? ` · ${ergebnis.quellenhinweis}` : ''}. Bitte alles
              prüfen – gespeichert wird erst mit dem Knopf unten.
            </p>
          }
          onSpeichern={async ({ rezept, bild }) => {
            setGespeichert(await speichereRezept(rezept, bild));
          }}
        />
      </>
    );
  }

  if (!istImporteur) {
    return (
      <div className="import-start">
        <div className="anleitung">
          <h3>Rezept vorschlagen</h3>
          <p>
            Du kannst hier Rezepte vorschlagen, die Alex dann sichtet und mit der
            KI-Erkennung in die Sammlung übernimmt.
          </p>
        </div>

        <div className="vorschlag-form">
          <label>
            Name des Gerichts
            <input value={v_name} onChange={(e) => setVName(e.target.value)} />
          </label>
          <label>
            Link zum Rezept
            <input
              type="url"
              placeholder="https://…"
              value={v_adresse}
              onChange={(e) => setVAdresse(e.target.value)}
            />
          </label>
          <label>
            Eigener Text oder Notiz
            <textarea
              rows={4}
              value={v_notiz}
              placeholder="Zutaten oder Zubereitung hier einfügen…"
              onChange={(e) => setVNotiz(e.target.value)}
            />
          </label>
          <button disabled={v_laeuft} onClick={v_senden}>
            {v_laeuft ? 'Wird gesendet…' : 'Vorschlagen'}
          </button>
        </div>

        {fehler && <p className="fehler">{fehler}</p>}

        {vorschlaege.length > 0 && (
          <div className="eigene-vorschlaege">
            <h4>Deine Vorschläge</h4>
            <div className="vorschlag-liste">
              {vorschlaege.map((v) => (
                <div key={v.id} className="vorschlag-karte">
                  <div className="vorschlag-info">
                    <strong>{v.name || 'Unbenannter Vorschlag'}</strong>
                    {v.adresse && (
                      <a href={v.adresse} target="_blank" rel="noreferrer">
                        Link öffnen
                      </a>
                    )}
                    <span className={`status-chip ${v.status}`}>
                      {v.status === 'offen' && 'Offen'}
                      {v.status === 'erledigt' && 'Übernommen'}
                      {v.status === 'abgelehnt' && 'Abgelehnt'}
                    </span>
                  </div>
                  {v.status === 'offen' && (
                    <button className="nebenknopf gefahr" onClick={() => v_zurueckziehen(v.id)}>
                      Zurückziehen
                    </button>
                  )}
                </div>
              ))}
            </div>
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="import-start">
      {vorschlaege.length > 0 && (
        <div className="sichten">
          <h3>Vorschläge zum Sichten</h3>
          <div className="vorschlag-liste">
            {vorschlaege.map((v) => (
              <div key={v.id} className="vorschlag-karte">
                <div className="vorschlag-info">
                  <strong>{v.name || 'Unbenannt'}</strong>
                  <span className="hinweis">von {v.vorgeschlagenVonName}</span>
                  {v.adresse && (
                    <a href={v.adresse} target="_blank" rel="noreferrer">
                      {v.adresse}
                    </a>
                  )}
                  {v.notiz && <p className="vorschlag-notiz">{v.notiz}</p>}
                </div>
                <div className="vorschlag-aktionen">
                  <button className="nebenknopf" onClick={() => v_laden(v)}>
                    In Formular laden
                  </button>
                  <button className="nebenknopf" onClick={() => v_erledigen(v.id)}>
                    Erledigt
                  </button>
                  <button className="nebenknopf gefahr" onClick={() => v_ablehnen(v.id)}>
                    Ablehnen
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="anleitung">
        <h3>So kommt ein Rezept in die Sammlung</h3>
        <ol>
          <li>
            <strong>Quelle wählen</strong> – die Adresse einer Rezeptseite, eine PDF-Datei
            oder ein Foto. Es wird nichts gespeichert.
          </li>
          <li>
            <strong>Ergebnis prüfen</strong> – alle Felder sind ausgefüllt und lassen sich
            ändern. Nichts ist endgültig.
          </li>
          <li>
            <strong>Speichern</strong> – erst mit dem Knopf am Ende landet das Rezept in der
            Sammlung und auf dem Handy.
          </li>
        </ol>
        <p>
          Word-Dateien vorher in Word über „Speichern unter" als PDF ablegen. Jeder Durchlauf
          kostet ein paar Cent; der Verbrauch wird nach der Erkennung angezeigt.
        </p>
      </div>

      <label>
        Adresse einer Rezeptseite
        <span className="hinweis">
          Chefkoch, HelloFresh, Familienkost und die meisten anderen Portale werden
          erkannt – das Bild der Seite wird gleich mitgeladen.
        </span>
        <div className="zeile">
          <input
            type="url"
            placeholder="https://www.chefkoch.de/rezepte/…"
            value={adresse}
            onChange={(e) => setAdresse(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && adresse.trim() && !laeuft) {
                void starte({ typ: 'url', inhalt: adresse.trim() });
              }
            }}
          />
          <button
            type="button"
            disabled={laeuft || !adresse.trim()}
            onClick={() => void starte({ typ: 'url', inhalt: adresse.trim() })}
          >
            Laden
          </button>
        </div>
      </label>

      <label>
        Datei (PDF oder Bild)
        <input
          type="file"
          accept="application/pdf,image/*"
          disabled={laeuft}
          onChange={(e) => dateiGewaehlt(e.target.files?.[0] ?? undefined)}
        />
      </label>

      <details>
        <summary>Oder Text einfügen</summary>
        <textarea
          rows={10}
          value={rohtext}
          placeholder="Rezepttext hier einfügen…"
          onChange={(e) => setRohtext(e.target.value)}
        />
        <button
          disabled={laeuft || !rohtext.trim()}
          onClick={() => void starte({ typ: 'text', inhalt: rohtext })}
        >
          Text auslesen
        </button>
      </details>

      {laeuft && <p className="hinweis">Vorlage wird ausgelesen… das dauert einen Moment.</p>}
      {fehler && <p className="fehler">{fehler}</p>}
    </div>
  );
}
