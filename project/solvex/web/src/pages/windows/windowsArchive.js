/**
 * Reine Hilfsfunktionen des Windows-Archivs.
 *
 * Bewusst ohne React-Bezug: So bleiben sie ohne Browser prüfbar und die
 * Komponente enthält nur noch Darstellung und Zustand.
 */

/**
 * Abgelegt werden ZIP-Archive und einzelne ausführbare Dateien.
 *
 * Die EXE kam dazu, weil nicht jede Windows-Anwendung ein Archiv ist: Ein
 * einzelnes Programm erst zu verpacken, nur um es hier ablegen zu können, ist
 * ein Umweg ohne Zweck.
 */
export const ACCEPTED_EXTENSIONS = ['.zip', '.exe'];

/**
 * Prüft die gewählte Datei.
 *
 * Entschieden wird ausschließlich über die Endung. Der MIME-Typ taugt hier
 * nicht: Windows meldet je nach installierten Programmen unterschiedliche oder
 * leere Typen - für ZIP ebenso wie für EXE -, eine MIME-Prüfung würde also
 * willkürlich ablehnen.
 */
export const validateArchive = (file) => {
  if (!file) return 'Bitte eine Datei auswählen.';
  if (file.size === 0) return 'Die Datei ist leer.';

  const name = file.name.toLowerCase();
  const hasAcceptedExtension = ACCEPTED_EXTENSIONS.some((ext) => name.endsWith(ext));
  if (!hasAcceptedExtension) {
    return 'Es werden nur ZIP-Archive und EXE-Dateien abgelegt.';
  }
  return null;
};

/** Lesbare Größenangabe ohne Nachkommastellen bei kleinen Werten. */
export const formatBytes = (bytes) => {
  const value = Number(bytes);
  if (!Number.isFinite(value) || value <= 0) return '—';
  if (value < 1024) return `${value} B`;
  if (value < 1024 * 1024) return `${Math.round(value / 1024)} KB`;
  const mb = value / (1024 * 1024);
  if (mb < 1024) return `${mb.toFixed(mb < 10 ? 1 : 0)} MB`;
  return `${(mb / 1024).toFixed(1)} GB`;
};

/**
 * Wandelt einen Firestore-Zeitstempel in ein deutsches Datum.
 * Verträgt sowohl Timestamp-Objekte als auch fehlende Werte.
 */
export const formatUploadDate = (value) => {
  if (!value) return '—';
  const date = typeof value?.toDate === 'function' ? value.toDate() : new Date(value);
  if (Number.isNaN(date.getTime())) return '—';
  return date.toLocaleDateString('de-DE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
};

/** Neueste Einträge zuerst; Einträge ohne Datum wandern ans Ende. */
export const sortByNewest = (entries) => {
  const millis = (value) => {
    if (!value) return 0;
    const date = typeof value?.toDate === 'function' ? value.toDate() : new Date(value);
    return Number.isNaN(date.getTime()) ? 0 : date.getTime();
  };
  return [...entries].sort((a, b) => millis(b.createdAt) - millis(a.createdAt));
};

/** Schlägt einen Anzeigenamen aus dem Dateinamen vor. */
export const suggestNameFromFile = (fileName = '') =>
  fileName
    .replace(/\.(zip|exe)$/i, '')
    .replace(/[_-]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
