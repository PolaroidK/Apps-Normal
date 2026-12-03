import { useEffect, useState } from 'react';
import { leseLokalesBild, ladeBilderLokal } from './lokaler-bestand.ts';

export function LokalesBild({ id, quelle }: { id: number; quelle: string }) {
  const [lokaleUrl, setLokaleUrl] = useState<string>();
  const [remoteFehler, setRemoteFehler] = useState(false);
  useEffect(() => {
    let aktiv = true, objekt: string | undefined;
    let lauf = 0;
    const lesen = async () => {
      const nummer = ++lauf;
      const daten = await leseLokalesBild(id).catch(() => undefined);
      if (!aktiv || nummer !== lauf) return;
      if (objekt) URL.revokeObjectURL(objekt);
      objekt = daten ? URL.createObjectURL(daten) : undefined;
      setLokaleUrl(objekt);
    };
    setLokaleUrl(undefined);
    setRemoteFehler(false);
    void lesen();
    window.addEventListener('bella-bilder', lesen);
    return () => {
      aktiv = false;
      window.removeEventListener('bella-bilder', lesen);
      if (objekt) URL.revokeObjectURL(objekt);
    };
  }, [id, quelle]);

  // Die lokale Kopie hat Vorrang. Vor dem ersten Offline-Download bleibt das
  // vorhandene Cloud-Bild dennoch sichtbar; nur für den Offline-Betrieb ist
  // der ausdrückliche Download nötig.
  const url = lokaleUrl ?? (remoteFehler ? undefined : quelle);
  return url ? (
    <img
      src={url}
      alt="Rezeptbild"
      loading="lazy"
      onError={() => { if (!lokaleUrl) setRemoteFehler(true); }}
    />
  ) : (
    <span className="bild-platzhalter" aria-label="Rezeptbild konnte nicht geladen werden">
      Bild nicht verfügbar
    </span>
  );
}
export function BilderSpeichern() {
  const [abbruch, setAbbruch] = useState<AbortController>();
  const [meldung, setMeldung] = useState('Rezeptbilder einmal herunterladen, danach offline ansehen. Am besten im WLAN.');
  useEffect(() => () => abbruch?.abort(), [abbruch]);
  async function starten() {
    const controller = new AbortController(); setAbbruch(controller);
    try {
      const dauerhaft = await navigator.storage?.persist?.().catch(() => false);
      const anzahl = await ladeBilderLokal(controller.signal, (n, gesamt) => setMeldung(`${n} von ${gesamt} Bildern gespeichert.`));
      setMeldung(`${anzahl} Bilder offline verfügbar.${dauerhaft ? '' : ' Der Browser kann den Speicher bei Platzmangel freigeben.'}`);
    } catch (f) { setMeldung(controller.signal.aborted ? 'Download angehalten. Bereits gespeicherte Bilder bleiben erhalten.' : f instanceof TypeError ? 'Bilddownload fehlgeschlagen. Bitte die Verbindung prüfen und erneut versuchen.' : (f as Error).message); }
    finally { setAbbruch(undefined); }
  }
  return <div className="offline-speicher"><p className="hinweis" role="status">{meldung}</p>
    {abbruch ? <button className="nebenknopf" onClick={() => abbruch.abort()}>Download anhalten</button> : <button className="nebenknopf" onClick={() => void starten()}>Bilder offline speichern / aktualisieren</button>}
  </div>;
}
