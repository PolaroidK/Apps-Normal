import { skaliereRezept } from './portionen.ts';
import { leseLokaleRezepte, speichereServerstand } from './lokaler-bestand.ts';
import { LokalesBild, BilderSpeichern } from './LokaleBilder.tsx';
import { useCallback, useEffect, useState, useRef } from 'react';
import { onAuthStateChanged, signInWithEmailAndPassword, signOut, type User } from 'firebase/auth';
import { auth } from './firebase.ts';
import { beobachteRezepte, ladeVorhandeneKategorien, mengenwort, type Rezept } from './rezepte.ts';
import ImportReiter from './ImportReiter.tsx';
import RezeptFormular from './RezeptFormular.tsx';
import Kochmodus from './Kochmodus.tsx';
import { aktualisiereRezept, loescheRezept } from './import-endpunkt.ts';
import { erstelleKorbiUebergabe, korbiLink } from './korbi.ts';
import { beobachteFavoriten, schalteFavorit, type FavoritEintrag } from './favoriten.ts';
import { ladeAnzeigename } from './konto.ts';

function Anmeldung() {
  const [email, setEmail] = useState('');
  const [passwort, setPasswort] = useState('');
  const [fehler, setFehler] = useState('');
  const [laeuft, setLaeuft] = useState(false);

  async function anmelden(ereignis: React.FormEvent) {
    ereignis.preventDefault();
    setFehler('');
    setLaeuft(true);
    try {
      await signInWithEmailAndPassword(auth, email, passwort);
    } catch {
      // Firebase nennt aus Sicherheitsgründen nicht, ob E-Mail oder Passwort
      // falsch war. Die Meldung bleibt deshalb bewusst allgemein.
      setFehler('Anmeldung fehlgeschlagen. Bitte E-Mail und Passwort prüfen.');
    } finally {
      setLaeuft(false);
    }
  }

  return (
    <form className="anmeldung" onSubmit={anmelden}>
      <h1>Bella Cucina</h1>
      <label>
        E-Mail
        <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
      </label>
      <label>
        Passwort
        <input
          type="password"
          value={passwort}
          onChange={(e) => setPasswort(e.target.value)}
          required
        />
      </label>
      {fehler && <p className="fehler">{fehler}</p>}
      <button type="submit" disabled={laeuft}>
        {laeuft ? 'Anmelden…' : 'Anmelden'}
      </button>
    </form>
  );
}

function RezeptKarte({
  rezept,
  bekannteKategorien,
  istFavorit,
  onFavorit,
  onKochen,
  onGeaendert,
}: {
  rezept: Rezept;
  bekannteKategorien: string[];
  istFavorit: boolean;
  onFavorit: () => void;
  onKochen: (rezept: Rezept) => void;
  onGeaendert: () => void;
}) {
  const [offen, setOffen] = useState(false);
  const [portionen, setPortionen] = useState(Math.max(1, rezept.portionen));
  const vorherigePortionen = useRef(rezept.portionen);
  useEffect(() => {
    const vorher = vorherigePortionen.current;
    setPortionen(p => p === Math.max(1, vorher) ? Math.max(1, rezept.portionen) : p);
    vorherigePortionen.current = rezept.portionen;
  }, [rezept.portionen]);
  const angepasst = skaliereRezept(rezept, portionen);
  const [bearbeiten, setBearbeiten] = useState(false);
  const [loeschfrage, setLoeschfrage] = useState(false);
  const [meldung, setMeldung] = useState('');
  const [fehler, setFehler] = useState('');

  // Das Formular arbeitet mit der Objektform von zubereitungZutaten, die Anzeige
  // mit flachen Listen – hier wird umgesetzt.
  if (bearbeiten) {
    return (
      <article className="karte offen">
        <div className="karte-inhalt einspaltig">
          <RezeptFormular
            ausgangswert={{
              name: rezept.name,
              kategorien: rezept.kategorien,
              portionen: rezept.portionen,
              zeit: rezept.zeit,
              schwierigkeit: rezept.schwierigkeit,
              zutatenGruppiert: rezept.zutatenGruppiert.length
                ? rezept.zutatenGruppiert
                : [{ gruppe: '', zutaten: rezept.zutaten }],
              zubereitung: rezept.zubereitung,
              zubereitungZutaten: rezept.zubereitungZutaten.map((z) => ({ zutaten: z })),
              tipps: rezept.tipps,
            }}
            bekannteKategorien={bekannteKategorien}
            vorhandenesBild={rezept.imageUrl}
            knopfText="Änderungen speichern"
            kopfzeile={
              <div className="bearbeiten-kopf">
                <h3>Rezept {rezept.id} bearbeiten</h3>
                <button className="nebenknopf" onClick={() => setBearbeiten(false)}>
                  Abbrechen
                </button>
              </div>
            }
            onSpeichern={async ({ rezept: geaendert, bild }) => {
              await aktualisiereRezept(rezept.id, geaendert, bild);
              setBearbeiten(false);
              onGeaendert();
            }}
          />
        </div>
      </article>
    );
  }

  function anKorbi(zutaten: string[]) {
    setFehler('');
    setMeldung('');
    try {
      const daten = erstelleKorbiUebergabe(angepasst, zutaten);
      const link = korbiLink(daten);
      setMeldung('Übergabe an Korbi wird gestartet.');
      window.location.assign(link);
    } catch (f) {
      setFehler((f as Error).message);
    }
  }

  return (
    <article className={offen ? 'karte offen' : 'karte'}>
      <div className="karte-kopfzeile">
        <button className="karte-kopf" onClick={() => setOffen(!offen)} aria-expanded={offen}>
          {rezept.imageUrl && <LokalesBild id={rezept.id} quelle={rezept.imageUrl} />}
          <div className="karte-text">
            <h3>{rezept.name}</h3>
            <p className="meta">
              {[
                rezept.zeit,
                `${portionen} ${mengenwort(rezept.kategorien, portionen)}`,
                rezept.schwierigkeit,
              ]
                .filter(Boolean)
                .join(' · ')}
            </p>
            <p className="kategorien">{rezept.kategorien.join(', ')}</p>
          </div>
        </button>
        <button
          className={istFavorit ? 'favorit aktiv' : 'favorit'}
          onClick={onFavorit}
          aria-pressed={istFavorit}
          title={istFavorit ? 'Aus den Favoriten entfernen' : 'Zu den Favoriten'}
        >
          {istFavorit ? '♥' : '♡'}
          <span className="nur-vorlesen">
            {istFavorit ? 'Aus den Favoriten entfernen' : 'Zu den Favoriten'}
          </span>
        </button>
      </div>

      {offen && (
        <div className="karte-inhalt">
          <section>
            <h4>Zutaten</h4>
            <div className="portionswahl" aria-label="Portionsgröße">
              <button className="nebenknopf" aria-label="Portionszahl verringern" disabled={portionen <= 1} onClick={() => setPortionen(p => p - 1)}>−</button>
              <span aria-live="polite">{portionen} {mengenwort(rezept.kategorien, portionen)}</span>
              <button className="nebenknopf" aria-label="Portionszahl erhöhen" disabled={portionen >= 9999} onClick={() => setPortionen(p => p + 1)}>+</button>
            </div>
            {angepasst.zutatenGruppiert.length > 0 ? (
              angepasst.zutatenGruppiert.map((gruppe, index) => (
                <div key={index}>
                  {gruppe.gruppe && <h5>{gruppe.gruppe}</h5>}
                  <ul>
                    {gruppe.zutaten.map((zutat, i) => (
                      <li key={i} className="zutat-uebergabe">{zutat}<button className="nebenknopf" aria-label={`${zutat} an Korbi übergeben`} onClick={() => anKorbi([zutat])}>+</button></li>
                    ))}
                  </ul>
                </div>
              ))
            ) : (
              <ul>
                {angepasst.zutaten.map((zutat, i) => (
                  <li key={i} className="zutat-uebergabe">{zutat}<button className="nebenknopf" aria-label={`${zutat} an Korbi übergeben`} onClick={() => anKorbi([zutat])}>+</button></li>
                ))}
              </ul>
            )}
          </section>

          <section>
            <h4>Zubereitung</h4>
            <ol>
              {rezept.zubereitung.map((schritt, index) => (
                <li key={index}>
                  {schritt}
                  {angepasst.zubereitungZutaten[index]?.length > 0 && (
                    <p className="schritt-zutaten">
                      {angepasst.zubereitungZutaten[index].join(' · ')}
                    </p>
                  )}
                </li>
              ))}
            </ol>
          </section>

          {rezept.tipps && (
            <section>
              <h4>Tipps</h4>
              <div className="tipps-block">
                <p>{rezept.tipps}</p>
              </div>
            </section>
          )}

          <div className="karte-aktionen">
            {loeschfrage ? (
              <>
                <p className="warnung">
                  Rezept {rezept.id} „{rezept.name}" endgültig löschen? Das lässt sich nicht
                  rückgängig machen und wirkt auf allen Geräten.
                </p>
                <button
                  className="gefahr"
                  onClick={async () => {
                    setFehler('');
                    try {
                      await loescheRezept(rezept.id, rezept.imageUrl);
                      onGeaendert();
                    } catch (f) {
                      setFehler(`Löschen fehlgeschlagen: ${(f as Error).message}`);
                    }
                  }}
                >
                  Ja, endgültig löschen
                </button>
                <button className="nebenknopf" onClick={() => setLoeschfrage(false)}>
                  Behalten
                </button>
              </>
            ) : (
              <>
                <button onClick={() => onKochen(angepasst)} disabled={rezept.zubereitung.length === 0}>
                  Kochmodus starten
                </button>
                <button className="nebenknopf" onClick={() => anKorbi(angepasst.zutaten)}>
                  Alle Zutaten an Korbi senden
                </button>
                <button disabled={!auth.currentUser} className="nebenknopf" onClick={() => setBearbeiten(true)}>
                  Rezept bearbeiten
                </button>
                <button disabled={!auth.currentUser} className="nebenknopf" onClick={() => setLoeschfrage(true)}>
                  Löschen
                </button>
              </>
            )}
            {meldung && <p className="meldung" role="status">{meldung}</p>}
            {fehler && <p className="fehler">{fehler}</p>}
          </div>
        </div>
      )}
    </article>
  );
}

function Rezeptliste({
  rezepte,
  laedt,
  fehler,
  bekannteKategorien,
  favoriten,
  onFavorit,
  onKochen,
  onGeaendert,
}: {
  rezepte: Rezept[];
  laedt: boolean;
  fehler: string;
  bekannteKategorien: string[];
  favoriten: FavoritEintrag[];
  onFavorit: (rezeptId: number) => void;
  onKochen: (rezept: Rezept) => void;
  onGeaendert: () => void;
}) {
  const [suche, setSuche] = useState('');
  const [kategorie, setKategorie] = useState('');
  const [nurFavoriten, setNurFavoriten] = useState(false);

  const favoritIds = new Set(favoriten.map((eintrag) => eintrag.rezeptId));

  // Für den Filter nur die Kategorien anbieten, die im Bestand vorkommen – eine
  // Auswahl ohne Treffer wäre irritierend.
  const kategorien = [...new Set(rezepte.flatMap((r) => r.kategorien))].sort((a, b) =>
    a.localeCompare(b, 'de'),
  );

  const gefiltert = rezepte.filter(
    (rezept) =>
      (!kategorie || rezept.kategorien.includes(kategorie)) &&
      (!suche || rezept.name.toLowerCase().includes(suche.toLowerCase())) &&
      (!nurFavoriten || favoritIds.has(rezept.id)),
  );

  if (laedt) {
    return (
      <div className="skelett-liste" aria-busy="true" aria-label="Rezepte werden geladen">
        {Array.from({ length: 8 }, (_, i) => (
          <div className="skelett" key={i}>
            <div className="skelett-bild" />
            <div className="skelett-zeile" />
            <div className="skelett-zeile kurz" />
          </div>
        ))}
      </div>
    );
  }


  return (
    <>
      {fehler && <p className="hinweis">{fehler}</p>}
      <BilderSpeichern />
      <div className="filter">
        <input
          type="search"
          placeholder="Rezept suchen…"
          value={suche}
          onChange={(e) => setSuche(e.target.value)}
        />
        <select value={kategorie} onChange={(e) => setKategorie(e.target.value)}>
          <option value="">Alle Kategorien</option>
          {kategorien.map((k) => (
            <option key={k} value={k}>
              {k}
            </option>
          ))}
        </select>
        <label className="ankreuz">
          <input
            type="checkbox"
            checked={nurFavoriten}
            onChange={(e) => setNurFavoriten(e.target.checked)}
          />
          Nur Favoriten ({favoritIds.size})
        </label>
      </div>

      <p className="hinweis">
        {gefiltert.length} von {rezepte.length} Rezepten
      </p>

      <div className="liste">
        {gefiltert.length === 0 ? (
          <div className="leer">
            <h3>Nichts gefunden</h3>
            <p>
              {nurFavoriten && favoritIds.size === 0
                ? 'Noch keine Favoriten. Das Herz an einer Rezeptkarte setzt einen – auch in der App sichtbar.'
                : suche || kategorie || nurFavoriten
                  ? 'Kein Rezept passt zu dieser Suche. Filter zurücksetzen oder anders suchen.'
                  : 'Noch keine Rezepte vorhanden.'}
            </p>
          </div>
        ) : (
          gefiltert.map((rezept) => (
            <RezeptKarte
              key={rezept.id}
              rezept={rezept}
              bekannteKategorien={bekannteKategorien}
              istFavorit={favoritIds.has(rezept.id)}
              onFavorit={() => onFavorit(rezept.id)}
              onKochen={onKochen}
              onGeaendert={onGeaendert}
            />
          ))
        )}
      </div>
    </>
  );
}

type Reiter = 'rezepte' | 'hinzufuegen';

export default function App() {
  const [nutzer, setNutzer] = useState<User | null>(null);
  const [geprueft, setGeprueft] = useState(false);
  const [anmelden, setAnmelden] = useState(false);
  const [reiter, setReiter] = useState<Reiter>('rezepte');
  const [kategorien, setKategorien] = useState<string[]>([]);
  const [nutzername, setNutzername] = useState<string>();

  // Gemeinsamer Rezeptstand für Auswahl und Kochmodus.
  const [rezepte, setRezepte] = useState<Rezept[]>([]);
  const [rezepteLaden, setRezepteLaden] = useState(true);
  const [rezeptfehler, setRezeptfehler] = useState('');
  const [stand, setStand] = useState(0);

  const [favoriten, setFavoriten] = useState<FavoritEintrag[]>([]);
  const [favoritfehler, setFavoritfehler] = useState('');
  const [kochen, setKochen] = useState<Rezept | null>(null);

  useEffect(() => {
    return onAuthStateChanged(auth, (angemeldet) => {
      setNutzer(angemeldet);
      setGeprueft(true);
    });
  }, []);

  useEffect(() => {
    let aktiv = true, serverDa = false;
    let warteschlange = Promise.resolve();
    void leseLokaleRezepte().then(lokal => { if (aktiv && !serverDa) { setRezepte(lokal); setRezepteLaden(false); } }).catch(() => { if (aktiv) setRezepteLaden(false); });
    const ende = beobachteRezepte(daten => {
      serverDa = true;
      if (aktiv) { setRezepte(daten); setRezeptfehler(''); setRezepteLaden(false); setKochen(alt => alt && daten.some(r => r.id === alt.id) ? alt : null); }
      warteschlange = warteschlange.then(() => speichereServerstand(daten)).then(() => { window.dispatchEvent(new Event('bella-bilder')); }).catch(() => {
        if (aktiv) setRezeptfehler('Der lokale Speicher ist nicht verfügbar. Bitte freien Speicher und die Browsereinstellungen prüfen.');
      });
    }, () => { if (aktiv) { setRezepteLaden(false); setRezeptfehler('Offline: Der gespeicherte Rezeptstand bleibt verfügbar.'); } });
    return () => { aktiv = false; ende(); };
  }, [stand]);

  // Die vorhandenen Kategorien gehen an den Import-Endpunkt, damit die Erkennung
  // der gelebten Schreibweise folgt statt einer festen Liste.
  useEffect(() => {
    if (!nutzer) return;
    void ladeVorhandeneKategorien().then(setKategorien).catch(() => setKategorien([]));
    void ladeAnzeigename().then(setNutzername).catch(() => setNutzername(undefined));
  }, [nutzer]);

  useEffect(() => {
    if (!nutzer) return;
    return beobachteFavoriten(setFavoriten, (f) =>
      setFavoritfehler(`Favoriten konnten nicht geladen werden: ${f.message}`),
    );
  }, [nutzer]);

  const umschaltenFavorit = useCallback(
    (rezeptId: number) => {
      if (!nutzer) { setAnmelden(true); return; }
      setFavoritfehler('');
      void schalteFavorit(favoriten, rezeptId, nutzername).catch((f: unknown) =>
        setFavoritfehler(`Favorit konnte nicht gespeichert werden: ${(f as Error).message}`),
      );
    },
    [favoriten, nutzername, nutzer],
  );

  if (!geprueft) return <p className="hinweis">Anmeldung wird geprüft…</p>;
  if (!nutzer && anmelden) return <><button onClick={() => setAnmelden(false)}>Zurück zu den Rezepten</button><Anmeldung /></>;

  if (kochen) {
    return <Kochmodus rezept={kochen} onBeenden={() => setKochen(null)} />;
  }

  return (
    <div className="app">
      <header>
        <h1>Bella Cucina</h1>
        <div className="kopf-rechts">
          <span>{nutzername ?? nutzer?.email}</span>
          {nutzer ? <button onClick={() => void signOut(auth)}>Abmelden</button> : <button onClick={() => setAnmelden(true)}>Anmelden</button>}
        </div>
      </header>

      <nav className="reiter">
        <button
          className={reiter === 'rezepte' ? 'aktiv' : ''}
          onClick={() => setReiter('rezepte')}
        >
          Rezepte
        </button>
        <button
          className={reiter === 'hinzufuegen' ? 'aktiv' : ''}
          onClick={() => nutzer ? setReiter('hinzufuegen') : setAnmelden(true)}
        >
          Rezepte hinzufügen
        </button>
      </nav>

      <main>
        {favoritfehler && <p className="fehler">{favoritfehler}</p>}
        {reiter === 'rezepte' && (
          <Rezeptliste
            rezepte={rezepte}
            laedt={rezepteLaden}
            fehler={rezeptfehler}
            bekannteKategorien={kategorien}
            favoriten={favoriten}
            onFavorit={umschaltenFavorit}
            onKochen={setKochen}
            onGeaendert={() => setStand((s) => s + 1)}
          />
        )}
        {reiter === 'hinzufuegen' && nutzer && (
          <ImportReiter bekannteKategorien={kategorien} nutzer={nutzer} />
        )}
      </main>
    </div>
  );
}
