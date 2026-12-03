import React, { useState, useEffect, useRef } from 'react';
import {
  Typography, Box, Button, Paper, IconButton, Dialog,
  DialogTitle, DialogContent, DialogActions, TextField,
  MenuItem, LinearProgress, Alert, Stack, CircularProgress,
  Grid, Snackbar, Chip, FormControlLabel, Switch, Checkbox
} from '@mui/material';
import {
  Add as AddIcon, Delete as DeleteIcon,
  CloudUpload as UploadIcon,
  Android as AndroidIcon, ArrowBackIosNew as MoveLeftIcon,
  ArrowForwardIos as MoveRightIcon, DragIndicator as DragIcon,
  Inventory2Outlined as EmptyIcon, Watch as WatchIcon
} from '@mui/icons-material';
import {
  subscribeToApps, saveApp, deleteApp, uploadFile, findAppByPackageName,
  replaceApp, deleteAssetUrl, downloadStorageUrlAsBlob, cleanupUnusedStorageFiles,
  subscribeToAppAreas, storageFolderForArea, PUBLIC_AREA_ID
} from '../services/firebaseService';
import { useAuth } from '../context/AuthContext';

import { CATEGORIES } from '../services/catalogCategories';
const CHANNELS = ['Stabil', 'Beta', 'Alpha'];
const SCREENSHOT_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
const ICON_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
const MAX_SCREENSHOT_WIDTH = 1440;
const MAX_SCREENSHOT_HEIGHT = 2560;
// Ordner, in den der Gradle-Task generateScreenshotAssets die Store-Screenshots
// jeder Solvex-App legt. Die Zahl deckt sich mit MAX_SCREENSHOTS dort.
const SCREENSHOT_ASSET_PATTERN = /^assets\/store-screenshots\/[^/]+\.(?:png|jpe?g|webp)$/;
const MAX_APK_SCREENSHOTS = 8;
// Store-Icon der App. Der Gradle-Task generateStoreIconAsset legt es hierhin;
// fehlt es, greift der Rückfall auf das Launcher-Icon aus dem Manifest.
const ICON_ASSET_PATTERN = /^assets\/store-icon\.(?:png|jpe?g|webp)$/;
// Kleiner darf ein Icon nicht sein: Die Kachel im Store misst 96 px, und ein
// aus dem Launcher gerettetes 48-px-Bild sähe darin ausgefranst aus.
const MIN_ICON_SIZE = 96;
// Beschreibung eines Store-Eintrags aus der APK. Der Schnitt verhindert, dass
// eine versehentlich mitgelieferte Textdatei den Eintrag flutet.
const MAX_DESCRIPTION_LENGTH = 4000;
const NORMALIZED_ICON_SIZE = 512;
const TRANSPARENT_ALPHA_THRESHOLD = 2;
// Der Store zeigt nur die jüngste Historie. Ältere Einträge fallen hinten weg,
// damit der Changelog nicht über Jahre anwächst.
const MAX_CHANGELOG_ENTRIES = 3;
const KNOWN_APP_CATEGORIES = {
  'solvex store': 'System',
  zeitblick: 'Produktivität',
  avendo: 'Produktivität',
  'bella cucina': 'Alltag & Zuhause',
  haushaltsbuch: 'Finanzen',
  juradeck: 'Lernen & Wissen',
  subsumcards: 'Lernen & Wissen',
  plansync: 'Produktivität',
  freshtrack: 'Alltag & Zuhause',
  monatsblick: 'Finanzen',
  railcheck: 'Beruf & Praxis',
  authra: 'Sicherheit',
  syncard: 'Produktivität',
};
const CATEGORY_ALIASES = {
  Beta: 'System',
  System: 'System',
  'System & Tools': 'System',
  'Store & Verwaltung': 'System',
  Kalender: 'Produktivität',
  'Kalender & Termine': 'Produktivität',
  Aufgaben: 'Produktivität',
  'Organisation & Aufgaben': 'Produktivität',
  'Planung & Produktivität': 'Produktivität',
  Planung: 'Produktivität',
  'Planung & Dienstpläne': 'Produktivität',
  Dienstplanung: 'Produktivität',
  Business: 'Produktivität',
  Lifestyle: 'Alltag & Zuhause',
  Haushalt: 'Alltag & Zuhause',
  Zuhause: 'Alltag & Zuhause',
  'Lifestyle & Haushalt': 'Alltag & Zuhause',
  'Rezepte & Kochen': 'Alltag & Zuhause',
  'Kochen & Rezepte': 'Alltag & Zuhause',
  'Arbeits-Apps': 'Beruf & Praxis',
  Arbeit: 'Beruf & Praxis',
  Beruf: 'Beruf & Praxis',
  Tools: 'System',
  Sicherheit: 'Sicherheit',
  Bildung: 'Lernen & Wissen',
  Wissen: 'Lernen & Wissen',
  Lernen: 'Lernen & Wissen',
  'Wissen & Bildung': 'Lernen & Wissen',
  'Recht & Lernen': 'Lernen & Wissen',
  Gesundheit: 'Gesundheit',
  'Gesundheit & Fitness': 'Gesundheit',
  Fitness: 'Gesundheit',
  Medien: 'Medien',
  'Medien & Entertainment': 'Medien',
  Entertainment: 'Medien',
  'Medien & Kommunikation': 'Kommunikation',
  Kommunikation: 'Kommunikation',
  'Kommunikation & Social': 'Kommunikation',
  Social: 'Kommunikation',
  'Smart Home & IoT': 'Smart Home',
  IoT: 'Smart Home',
  'Entwicklung & Test': 'Entwicklung',
  Test: 'Entwicklung',
  'Nachrichten & Wetter': 'News & Wetter',
  Nachrichten: 'News & Wetter',
  Wetter: 'News & Wetter',
  'Shopping & Angebote': 'Shopping',
  Angebote: 'Shopping',
};
const DEFAULT_PUBLISHER = {
  publisherId: '',
  publisherName: '',
  publisherAvatarUrl: '',
};
const PUBLISHER_IDENTITIES = [
  { match: /yves/i, publisherId: 'YvesProductivity', publisherName: 'Yves' },
  { match: /(alex|klewer|benjamin|solvex)/i, publisherId: 'Solvex', publisherName: 'Alex' },
];
const appIconFrameSx = {
  width: 60,
  height: 60,
  borderRadius: '8px',
  objectFit: 'cover',
  display: 'block',
  boxShadow: '0 4px 12px rgba(0,0,0,0.08)',
};

const appIconPreviewStyle = {
  width: 80,
  height: 80,
  borderRadius: '8px',
  objectFit: 'cover',
  display: 'block',
  boxShadow: '0 6px 16px rgba(0,0,0,0.12)',
};

const dialogFieldSx = {
  '& .MuiFilledInput-root': {
    borderRadius: '8px',
    backgroundColor: 'background.paper',
    border: '1px solid',
    borderColor: 'divider',
    overflow: 'hidden',
    transition: 'border-color .16s ease, background-color .16s ease',
    '&:before, &:after': { display: 'none' },
    '&:hover': {
      backgroundColor: 'background.paper',
      borderColor: 'primary.light',
    },
    '&.Mui-focused': {
      backgroundColor: 'background.paper',
      borderColor: 'primary.main',
    },
    '&.MuiInputBase-multiline': {
      alignItems: 'flex-start',
      pt: 2.8,
    },
  },
  '& .MuiInputLabel-root': {
    color: 'text.secondary',
    fontSize: '.78rem',
    fontWeight: 850,
    transform: 'translate(12px, 7px) scale(.88)',
  },
  '& .MuiInputLabel-root.Mui-focused': {
    color: 'primary.main',
  },
  '& .MuiInputLabel-shrink': {
    transform: 'translate(12px, 7px) scale(.88)',
  },
  '& .MuiFilledInput-input': {
    pt: '22px',
    pb: '8px',
  },
  '& .MuiFilledInput-inputSizeSmall': {
    pt: '21px',
    pb: '7px',
  },
  '& .MuiFilledInput-inputMultiline': {
    pt: 0,
    pb: 0,
  },
  '& .MuiFormHelperText-root': {
    mx: 0.25,
    mt: 0.5,
  },
};

const UPLOAD_LABELS = {
  apk: 'Handy APK',
  wearApk: 'Watch APK',
  icon: 'Icon',
  screenshot: 'Screenshots',
  normalizeIcons: 'Icon-Normalisierung',
};

const Apps = () => {
  const [apps, setApps] = useState([]);
  const { currentUser, userProfile, isAdmin, areas } = useAuth();
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState(false);
  const [editId, setEditId] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleteConfirmText, setDeleteConfirmText] = useState('');
  const [deleting, setDeleting] = useState(false);
  const [success, setSuccess] = useState(null);
  const [replaceTarget, setReplaceTarget] = useState(null);
  const [pendingSaveData, setPendingSaveData] = useState(null);
  const [saving, setSaving] = useState(false);
  const [normalizingIcons, setNormalizingIcons] = useState(false);
  const [uploadTasks, setUploadTasks] = useState({});
  const [iconReviewOpen, setIconReviewOpen] = useState(false);
  const [iconReviewSelectedIds, setIconReviewSelectedIds] = useState([]);
  const [iconReviewItems, setIconReviewItems] = useState([]);
  const [generatingIconReview, setGeneratingIconReview] = useState(false);
  const [cleaningUp, setCleaningUp] = useState(false);

  // Upload States
  const [uploadProgress, setUploadProgress] = useState(0);
  const [activeUpload, setActiveUpload] = useState(null); // Legacy guard for long-running single actions
  const isUploading = Object.keys(uploadTasks).length > 0 || !!activeUpload;
  const [isReadingApk, setIsReadingApk] = useState(false);
  const [apkMetadata, setApkMetadata] = useState(null);
  const [screenshotQueue, setScreenshotQueue] = useState([]);
  const [draggedScreenshotIndex, setDraggedScreenshotIndex] = useState(null);
  const [error, setError] = useState(null);

  // Form State
  const [formData, setFormData] = useState({
    appName: '',
    packageName: '',
    wearPackageName: '',
    version: '',
    versionCode: 0,
    wearVersion: '',
    wearVersionCode: 0,
    description: '',
    category: 'Produktivität',
    releaseChannel: 'Stabil',
    changelog: '',
    iconUrl: '',
    // Inhaltshash des Icons. Wie bei den Screenshots erkennt der APK-Upload
    // daran, ob das Bild in der APK dasselbe geblieben ist.
    iconHash: '',
    apkUrl: '',
    apkFileName: '',
    wearApkUrl: '',
    wearApkFileName: '',
    // Leerer Text heißt: für alle sichtbar. Sonst die Kennung des Bereichs,
    // dessen freigeschaltete Konten den Eintrag allein sehen.
    areaId: PUBLIC_AREA_ID,
    // Der Name des Bereichs liegt am Eintrag und nicht nur am Bereichsdokument:
    // Ein Mitglied darf dieses nicht lesen, dort stehen die Adressen der
    // anderen. Für die Überschrift im Store braucht es den Namen trotzdem.
    areaName: '',
    screenshots: [],
    // Inhaltshashes der Screenshots in derselben Reihenfolge. Nur damit erkennt
    // der APK-Upload, ob die Bilder in der APK dieselben geblieben sind.
    screenshotHashes: [],
    supportedDevices: ['Smartphone'],
    ...DEFAULT_PUBLISHER,
  });

  // Vom APK-Upload abgelöste Screenshots und Icons. Sie werden erst nach einem
  // erfolgreichen Speichern gelöscht, damit ein abgebrochener Dialog keine
  // Bilder entfernt, auf die der gespeicherte Eintrag noch zeigt.
  const supersededAssetsRef = useRef([]);

  const [appAreas, setAppAreas] = useState([]);

  // Der APK-Upload läuft über mehrere await-Schritte. Die Closure hält dabei
  // einen alten formData-Stand fest; für den Screenshot-Abgleich braucht es
  // aber den aktuellen.
  const formDataRef = useRef(formData);
  useEffect(() => {
    formDataRef.current = formData;
  }, [formData]);

  useEffect(() => {
    // Firestore-Regeln filtern nicht: Ein Konto ohne Admin-Recht, das `apps`
    // ohne Einschränkung liest, bekommt einen Fehler statt einer gekürzten
    // Liste. Der Dienst stellt deshalb je Bereich eine eigene Abfrage.
    const unsubscribe = subscribeToApps((data) => {
      setApps(data);
      setLoading(false);
    }, (err) => {
      setError('Apps konnten nicht geladen werden: ' + err.message);
      setLoading(false);
    }, { isAdmin, areas });
    return () => unsubscribe();
  }, [isAdmin, areas]);

  useEffect(() => {
    // Bereiche darf nur ein Admin lesen; für alle anderen bliebe die Abfrage
    // ohnehin an den Regeln hängen.
    if (!isAdmin) {
      setAppAreas([]);
      return undefined;
    }
    const unsubscribe = subscribeToAppAreas(setAppAreas, () => setAppAreas([]));
    return () => unsubscribe();
  }, [isAdmin]);

  const translateErrorMessage = (error) => {
    if (!error) return 'Ein unbekannter Fehler ist aufgetreten.';
    const msg = error.message || String(error);

    console.error('Original Fehler:', error);

    if (msg.includes('undefined')) {
      const fieldMatch = msg.match(/field ([a-zA-Z0-9]+)/);
      const fieldName = fieldMatch ? fieldMatch[1] : 'unbekannt';
      return `Fehler: Das Feld "${fieldName}" ist leer oder ungültig. Bitte prüfe die Eingaben.`;
    }

    if (msg.includes('permission-denied') || msg.includes('unauthorized')) {
      return 'Zugriff verweigert: Du hast nicht die nötigen Rechte, um diese Änderung vorzunehmen.';
    }

    if (msg.includes('quota-exceeded')) {
      return 'Speicherlimit erreicht: Der Firebase-Speicher ist voll.';
    }

    if (msg.includes('network-request-failed')) {
      return 'Netzwerkfehler: Bitte prüfe deine Internetverbindung.';
    }

    if (msg.includes('not-found')) {
      return 'Nicht gefunden: Die angeforderte Datei oder der Eintrag existiert nicht mehr.';
    }

    // Falls wir keine spezifische Übersetzung haben, säubern wir die Nachricht zumindest
    return msg.replace('Function updateDoc() called with invalid data. ', '')
              .replace('Unsupported field value: ', 'Ungültiger Wert: ')
              .replace('in document', 'im Dokument');
  };

  const countStorageCleanupFailures = (results = []) => (
    results.filter((result) => result.status === 'rejected').length
  );

  const storageCleanupHint = (failedCount) => (
    failedCount > 0
      ? ` ${failedCount} alte Datei${failedCount === 1 ? '' : 'en'} konnte${failedCount === 1 ? '' : 'n'} nicht automatisch gelöscht werden.`
      : ''
  );

  const handleOpen = (app = null) => {
    if (app && !canEditApp(app)) {
      setError('Nur Admins dürfen diesen Eintrag bearbeiten.');
      return;
    }
    setApkMetadata(null);
    supersededAssetsRef.current = [];
    const publisherIdentity = resolvePublisherIdentity();
    if (app) {
      setEditId(app.id);
      setFormData({
        appName: app.appName || '',
        packageName: app.packageName || '',
        wearPackageName: app.wearPackageName || '',
        version: app.version || '',
        versionCode: app.versionCode || 0,
        wearVersion: app.wearVersion || '',
        wearVersionCode: app.wearVersionCode || 0,
        description: app.description || '',
        category: normalizeCategory(app.category),
        releaseChannel: app.releaseChannel || 'Stabil',
        changelog: app.changelog || '',
        iconUrl: app.iconUrl || '',
        iconHash: app.iconHash || '',
        apkUrl: app.apkUrl || '',
        apkFileName: app.apkFileName || '',
        wearApkUrl: app.wearApkUrl || '',
        wearApkFileName: app.wearApkFileName || '',
        areaId: app.areaId || PUBLIC_AREA_ID,
        areaName: app.areaName || '',
        screenshots: app.screenshots || [],
        screenshotHashes: app.screenshotHashes || [],
        supportedDevices: app.supportedDevices || ['Smartphone'],
        publisherId: app.publisherId || DEFAULT_PUBLISHER.publisherId,
        publisherName: app.publisherName || DEFAULT_PUBLISHER.publisherName,
        publisherAvatarUrl: app.publisherAvatarUrl || '',
        ownerUid: app.ownerUid || '',
        ownerEmail: app.ownerEmail || '',
      });
    } else {
      setEditId(null);
      setFormData({
        appName: '',
        packageName: '',
        wearPackageName: '',
        version: '',
        versionCode: 0,
        description: '',
        category: 'Produktivität',
        releaseChannel: 'Stabil',
        changelog: '',
        iconUrl: '',
        iconHash: '',
        apkUrl: '',
        apkFileName: '',
        wearApkUrl: '',
        wearApkFileName: '',
        areaId: PUBLIC_AREA_ID,
        areaName: '',
        screenshots: [],
        screenshotHashes: [],
        supportedDevices: ['Smartphone'],
        publisherId: publisherIdentity.publisherId,
        publisherName: publisherIdentity.publisherName,
        publisherAvatarUrl: '',
      });
    }
    setOpen(true);
  };

  const handleClose = (_, reason) => {
    if (reason === 'backdropClick') return;
    if (isUploading) return; // Prevent closing while uploading
    // Ein abgebrochener Dialog löscht nichts: Die abgelösten Dateien gehören
    // weiterhin zum gespeicherten Eintrag.
    supersededAssetsRef.current = [];
    setOpen(false);
    setError(null);
  };

  const startUploadTask = (key, label = UPLOAD_LABELS[key] || key) => {
    setUploadTasks(prev => ({
      ...prev,
      [key]: { label, progress: 0, detail: 'Wird vorbereitet...' },
    }));
  };

  const updateUploadTask = (key, progress, detail = 'Wird hochgeladen...') => {
    setUploadTasks(prev => ({
      ...prev,
      [key]: {
        label: prev[key]?.label || UPLOAD_LABELS[key] || key,
        progress: Math.round(progress),
        detail,
      },
    }));
  };

  const finishUploadTask = (key) => {
    setUploadTasks(prev => {
      const next = { ...prev };
      delete next[key];
      return next;
    });
  };

  const resolvePublisherId = () => {
    return formData.publisherId.trim() || resolvePublisherIdentity().publisherId;
  };

  const resolvePublisherName = () => {
    return formData.publisherName.trim() || resolvePublisherIdentity().publisherName || 'Publisher';
  };

  const resolvePublisherIdentity = () => {
    const emailIdentity = PUBLISHER_IDENTITIES.find((identity) => identity.match.test(currentUser?.email || ''));
    if (emailIdentity) return emailIdentity;

    const candidates = [
      userProfile?.publisherId,
      userProfile?.publisherName,
      userProfile?.displayName,
      currentUser?.displayName,
      currentUser?.email,
    ].filter(Boolean);
    const haystack = candidates.join(' ');
    const matchedIdentity = PUBLISHER_IDENTITIES.find((identity) => identity.match.test(haystack));
    const profilePublisherId = userProfile?.publisherId && userProfile.publisherId !== currentUser?.uid
      ? userProfile.publisherId
      : '';
    return {
      publisherId: matchedIdentity?.publisherId || profilePublisherId || '',
      publisherName: userProfile?.publisherName || matchedIdentity?.publisherName || currentUser?.displayName || currentUser?.email || '',
    };
  };

  const normalizeCategory = (category) => {
    if (!category) return 'Produktivität';
    if (CATEGORIES.includes(category)) return category;
    return CATEGORY_ALIASES[category] || 'Produktivität';
  };

  const getStorageFileName = (url, fallback = 'APK hinterlegt') => {
    if (!url || url === 'pending') return '';
    try {
      const parsedUrl = new URL(url);
      const objectPath = parsedUrl.pathname.split('/o/')[1];
      if (!objectPath) return fallback;
      const decodedPath = decodeURIComponent(objectPath);
      return decodedPath.split('/').pop() || fallback;
    } catch {
      const cleanUrl = url.split('?')[0];
      return decodeURIComponent(cleanUrl.split('/').pop() || fallback);
    }
  };

  const getApkDisplayName = (fileName, url, version, versionCode) => {
    const name = fileName || getStorageFileName(url);
    const versionInfo = [version, versionCode ? `Code ${versionCode}` : ''].filter(Boolean).join(' · ');
    if (!name && !versionInfo) return '';
    return [name || 'APK hinterlegt', versionInfo].filter(Boolean).join(' · ');
  };

  const formatChangelogDate = (date = new Date()) => {
    return new Intl.DateTimeFormat('de-DE', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    }).format(date);
  };

  const splitChangelogEntries = (changelog = '') => {
    const trimmed = changelog.trim();
    if (!trimmed) return [];
    return trimmed
      .split(/\n(?=\d{2}\.\d{2}\.\d{4}\s+·\s+)/)
      .map((entry) => entry.trim())
      .filter(Boolean);
  };

  // Kürzt einen Changelog auf die jüngsten Einträge. Bewusst eine eigene
  // Funktion: Der Schnitt darf nicht nur beim APK-Upload greifen, sondern muss
  // auch bei von Hand bearbeiteten Texten und Altbeständen wirken.
  const limitChangelogEntries = (changelog = '') => {
    const entries = splitChangelogEntries(changelog);
    if (entries.length <= MAX_CHANGELOG_ENTRIES) return changelog.trim();
    return entries.slice(0, MAX_CHANGELOG_ENTRIES).join('\n\n');
  };

  const normalizeExtractedChangelog = (value = '') => {
    const text = String(value)
      .replace(/\\n/g, '\n')
      .replace(/\r\n?/g, '\n')
      .split('\n')
      .map((line) => line.trim())
      .filter(Boolean)
      .join('\n')
      .trim();
    if (!text || text.length < 4) return '';
    if (/^(true|false|null|undefined|0|1)$/i.test(text)) return '';
    return text;
  };

  const collectManifestMetaData = (source) => {
    const items = [];
    const stack = [source];
    const seen = new Set();

    while (stack.length > 0) {
      const current = stack.pop();
      if (!current || typeof current !== 'object' || seen.has(current)) continue;
      seen.add(current);

      if (Array.isArray(current)) {
        current.forEach((item) => stack.push(item));
        continue;
      }

      if (Array.isArray(current.metaData)) {
        current.metaData.forEach((item) => {
          if (item && typeof item === 'object') items.push(item);
        });
      }

      Object.values(current).forEach((value) => {
        if (value && typeof value === 'object') stack.push(value);
      });
    }

    return items;
  };

  const extractChangelogFromManifest = (result) => {
    const wantedNames = [
      'changelog',
      'change_log',
      'release_notes',
      'releaseNotes',
      'whats_new',
      'whatsNew',
      'what_is_new',
      'de.solvex.changelog',
      'de.solvex.release_notes',
      'de.solvex.whats_new',
      'io.solvex.changelog',
      'io.solvex.release_notes',
      'io.solvex.whats_new',
    ].map((name) => name.toLowerCase());

    const metaData = collectManifestMetaData(result);
    for (const item of metaData) {
      const name = String(item.name || item.key || '').toLowerCase();
      if (!wantedNames.includes(name)) continue;
      const rawValue = item.value ?? item.resource ?? item.text ?? item.content ?? '';
      const normalized = normalizeExtractedChangelog(Array.isArray(rawValue) ? rawValue.join('\n') : rawValue);
      if (normalized && !normalized.startsWith('@')) return normalized;
    }

    return normalizeExtractedChangelog(findNestedValue(result, wantedNames));
  };

  const bufferToText = (value) => {
    if (!value) return '';
    if (typeof value === 'string') return value;
    if (value instanceof ArrayBuffer) return new TextDecoder('utf-8').decode(value);
    if (value.buffer instanceof ArrayBuffer) {
      const view = value instanceof Uint8Array
        ? value
        : new Uint8Array(value.buffer, value.byteOffset || 0, value.byteLength || value.length || undefined);
      return new TextDecoder('utf-8').decode(view);
    }
    if (typeof value.toString === 'function') return value.toString('utf-8');
    return '';
  };

  const readChangelogFileFromApk = async (parser) => {
    const entryPatterns = [
      /^assets\/(?:release[-_ ]?notes|changelog|changes|whats[-_ ]?new)\.(?:txt|md|json)$/i,
      /^res\/raw\/(?:release[-_ ]?notes|changelog|changes|whats[-_ ]?new)\.(?:txt|md|json)$/i,
    ];

    for (const pattern of entryPatterns) {
      try {
        const content = await parser.parser?.getEntry?.(pattern);
        const normalized = normalizeExtractedChangelog(bufferToText(content));
        if (normalized) return normalized;
      } catch {
        // Nicht jede APK enthält solche Dateien.
      }
    }

    return '';
  };

  const formatExtractedChangelog = (text) => {
    let normalized = normalizeExtractedChangelog(text);
    if (/^\s*[{[]/.test(normalized)) {
      try {
        const parsed = JSON.parse(normalized);
        normalized = normalizeExtractedChangelog(
          parsed.changelog ||
          parsed.releaseNotes ||
          parsed.release_notes ||
          parsed.whatsNew ||
          parsed.whats_new ||
          (Array.isArray(parsed.changes) ? parsed.changes.join('\n') : '')
        );
      } catch {
        // Textdateien dürfen normales Markdown/Text sein.
      }
    }
    if (!normalized) return '';
    if (/^\s*[-•]/m.test(normalized)) return normalized;
    return normalized
      .split('\n')
      .map((line) => line.replace(/^[-•]\s*/, '').trim())
      .filter(Boolean)
      .map((line) => `- ${line}`)
      .join('\n');
  };

  // Nur die Handy-APK liefert Änderungen; Uhr-APKs tragen keinen Changelog.
  const createChangelogSuggestion = (metadata, previousChangelog = '') => {
    const target = 'Version';
    const version = metadata.version ? ` ${metadata.version}` : '';
    const code = metadata.versionCode ? ` (Build ${metadata.versionCode})` : '';
    const header = `${formatChangelogDate()} · ${target}${version}${code}`;
    const entries = splitChangelogEntries(previousChangelog);
    const alreadyCurrent = entries[0]?.includes(`${target}${version}${code}`);
    if (alreadyCurrent) return limitChangelogEntries(previousChangelog);

    const extractedChangelog = formatExtractedChangelog(metadata.changelog || metadata.releaseNotes || '');
    if (!extractedChangelog) return limitChangelogEntries(previousChangelog);

    const nextEntry = `${header}\n${extractedChangelog}`;
    return limitChangelogEntries([nextEntry, ...entries].join('\n\n'));
  };

  const inferCategory = (value = '') => {
    const normalized = value.toLowerCase().trim();
    const knownMatch = Object.entries(KNOWN_APP_CATEGORIES).find(([name]) => normalized.includes(name));
      if (knownMatch) return knownMatch[1];
    const isSolvexStore = normalized.includes('de.solvex.store');
    if (/store|console|verwaltung|admin|system/.test(normalized)) return isSolvexStore ? 'System' : 'Produktivität';
    if (/security|sicherheit|auth|vpn|proxy|lock/.test(normalized)) return 'Sicherheit';
    if (/calendar|kalender|termin|task|todo|aufgabe|plan|sync|dienst|schicht|productivity|produktivität/.test(normalized)) return 'Produktivität';
    if (/cook|recipe|rezept|cucina|küche|kueche|lifestyle|haushalt|home/.test(normalized)) return 'Alltag & Zuhause';
    if (/finance|geld|budget|haushalt|konto|einnahme|ausgabe|rechner/.test(normalized)) return 'Finanzen';
    if (/jura|stgb|bgb|recht|subsum|lernen|bildung|education|flashcard|kartei/.test(normalized)) return 'Lernen & Wissen';
    if (/bahn|zug|train|rail|check|arbeit|job|work/.test(normalized)) return 'Beruf & Praxis';
    if (/medien|media|video|audio|music|film|movie|entertainment|streaming/.test(normalized)) return 'Medien';
    if (/kommu|chat|social|nachricht|message|messenger|mail|kontakt/.test(normalized)) return 'Kommunikation';
    if (/health|gesundheit|fitness|sport|run|workout|track|doc|arzt/.test(normalized)) return 'Gesundheit';
    if (/home|smart|iot|licht|light|sensor|steuerung/.test(normalized)) return 'Smart Home';
    if (/test|beta|dev|entwick|internal|sandbox/.test(normalized)) return 'Entwicklung';
    if (/news|nachricht|wetter|weather|info|zeitung/.test(normalized)) return 'News & Wetter';
    if (/shop|kauf|angebo|deal|einkauf|store|market/.test(normalized)) return 'Shopping';
    if (/spiel|game|zock/.test(normalized)) return 'Spiele';
    return 'Produktivität';
  };

  const loadApkParser = () => new Promise((resolve, reject) => {
    if (window.AppInfoParser) {
      resolve(window.AppInfoParser);
      return;
    }
    const existingScript = document.querySelector('script[data-solvex-apk-parser="true"]');
    if (existingScript) {
      existingScript.addEventListener('load', () => resolve(window.AppInfoParser), { once: true });
      existingScript.addEventListener('error', () => reject(new Error('APK-Parser konnte nicht geladen werden.')), { once: true });
      return;
    }
    const script = document.createElement('script');
    script.src = '/vendor/app-info-parser.min.js';
    script.async = true;
    script.dataset.solvexApkParser = 'true';
    script.onload = () => window.AppInfoParser ? resolve(window.AppInfoParser) : reject(new Error('APK-Parser ist nicht verfügbar.'));
    script.onerror = () => reject(new Error('APK-Parser konnte nicht geladen werden.'));
    document.body.appendChild(script);
  });

  const findNestedValue = (source, keys) => {
    if (!source || typeof source !== 'object') return '';
    const stack = [source];
    const normalizedKeys = keys.map((key) => key.toLowerCase());
    const isPrimitive = (value) => ['string', 'number', 'boolean'].includes(typeof value);

    while (stack.length > 0) {
      const current = stack.pop();
      if (!current || typeof current !== 'object') continue;

      if (Array.isArray(current)) {
        current.forEach((item) => stack.push(item));
        continue;
      }

      const entries = Object.entries(current);
      for (const [key, value] of entries) {
        const normalizedKey = key.toLowerCase();
        if (normalizedKeys.includes(normalizedKey) && isPrimitive(value) && String(value).trim()) {
          return String(value).trim();
        }
        if (
          isPrimitive(value) &&
          normalizedKeys.includes(String(value).toLowerCase()) &&
          isPrimitive(current.value) &&
          String(current.value).trim()
        ) {
          return String(current.value).trim();
        }
      }
      entries.forEach(([, value]) => {
        if (value && typeof value === 'object') stack.push(value);
      });
    }

    return '';
  };

  const translateApkError = (error) => {
    const message = error?.message || '';
    const code = error?.code || '';
    const context = error?.solvexUploadContext;
    const debugDetails = context
      ? ` Details: UID ${context.uid || 'unbekannt'}, E-Mail ${context.email || 'unbekannt'}, Bucket ${context.bucket || 'unbekannt'}, Pfad ${context.fullPath || 'unbekannt'}, Code ${code || 'unbekannt'}.`
      : '';
    if (code === 'storage/unauthorized' || /storage\/unauthorized|permission to access|permission-denied|unauthorized/i.test(message)) {
      return `Du hast keine Berechtigung, diese APK in Firebase Storage hochzuladen. Bitte prüfe deine Admin-Rechte oder die Storage-Regeln.${debugDetails}`;
    }
    if (/Cannot convert object to primitive value/i.test(message)) {
      return 'Die APK-Metadaten enthalten ein unerwartetes Format. Bitte prüfe die Manifest-Metadaten der APK.';
    }
    if (/AndroidManifest\.xml/i.test(message)) {
      return 'Die APK enthält kein lesbares AndroidManifest.xml.';
    }
    if (/Unsupported file type/i.test(message)) {
      return 'Dieser Dateityp wird nicht unterstützt. Bitte wähle eine APK-Datei aus.';
    }
    return message || 'Die APK konnte nicht gelesen werden.';
  };

  const ensureFileIsNotEmpty = (file) => {
    if (!file || file.size <= 0) {
      throw new Error(`${file?.name || 'Datei'} ist leer oder konnte nicht gelesen werden.`);
    }
  };

  const ensureApkFile = (file) => {
    ensureFileIsNotEmpty(file);
    if (!file.name.toLowerCase().endsWith('.apk')) {
      throw new Error('Bitte wähle eine APK-Datei aus.');
    }
  };

  const ensureIconFile = (file) => {
    ensureFileIsNotEmpty(file);
    if (!ICON_TYPES.includes(file.type)) {
      throw new Error('Das Icon muss JPG, PNG oder WEBP sein.');
    }
  };

  const imageTypeFromName = (name) => {
    const extension = name.slice(name.lastIndexOf('.') + 1).toLowerCase();
    if (extension === 'jpg' || extension === 'jpeg') return 'image/jpeg';
    if (extension === 'webp') return 'image/webp';
    return 'image/png';
  };

  // Inhaltshash je Bild. Damit erkennt der Upload, ob die Screenshots in der APK
  // dieselben geblieben sind, ohne die Bilder zu vergleichen oder blind neu
  // hochzuladen. Gleiches Prinzip wie beim Icon-Abgleich der Web-Apps.
  const hashBlob = async (blob) => {
    const digest = await crypto.subtle.digest('SHA-256', await blob.arrayBuffer());
    return Array.from(new Uint8Array(digest))
      .map((byte) => byte.toString(16).padStart(2, '0'))
      .join('');
  };

  const listApkEntryNames = (parser) => new Promise((resolve) => {
    const unzip = parser?.parser?.unzip;
    if (typeof unzip?.getEntries !== 'function') {
      resolve([]);
      return;
    }
    try {
      unzip.getEntries((error, entries) => {
        if (error || !Array.isArray(entries)) {
          resolve([]);
          return;
        }
        resolve(entries.map((entry) => String(entry?.filename || '')).filter(Boolean));
      });
    } catch {
      resolve([]);
    }
  });

  const readScreenshotsFromApk = async (parser, entryNames) => {
    const names = entryNames
      .filter((name) => SCREENSHOT_ASSET_PATTERN.test(name.toLowerCase()))
      .sort((first, second) => first.localeCompare(second, 'de'))
      .slice(0, MAX_APK_SCREENSHOTS);
    if (names.length === 0) return [];

    // Je Datei eine eigene Suchregel, dafür alles in einem einzigen Durchlauf:
    // getEntry liefert pro Regel nur einen Treffer, und der Mehrfachmodus der
    // Zip-Bibliothek gibt Arrays statt Einträge zurück. Als Regel dient der
    // vollständige, kleingeschriebene Eintragsname – die Bibliothek prüft
    // Zeichenketten als Teilstring des ebenfalls kleingeschriebenen Namens, und
    // ein vollständiger Pfad ist innerhalb einer APK eindeutig.
    const rules = names.map((name) => name.toLowerCase());
    let entries = {};
    try {
      entries = await parser.parser.getEntries(rules, 'blob');
    } catch {
      return [];
    }

    const screenshots = [];
    for (let index = 0; index < names.length; index += 1) {
      const blob = entries?.[rules[index]];
      if (!blob || !blob.size) continue;
      const fileName = names[index].slice(names[index].lastIndexOf('/') + 1);
      screenshots.push({
        file: new File([blob], fileName, { type: imageTypeFromName(fileName) }),
        hash: await hashBlob(blob),
      });
    }
    return screenshots;
  };

  // Die Beschreibung darf mehrere Absätze haben – anders als der Changelog, bei
  // dem jede Zeile ein eigener Punkt ist. Leerzeilen bleiben deshalb erhalten,
  // nur Einrückungen und mehr als eine Leerzeile am Stück fallen weg.
  const normalizeExtractedDescription = (value = '') => {
    const text = String(value)
      .replace(/\\n/g, '\n')
      .replace(/\r\n?/g, '\n')
      .split('\n')
      .map((line) => line.replace(/\s+$/, ''))
      .join('\n')
      .replace(/\n{3,}/g, '\n\n')
      .trim();
    if (!text || text.length < 12) return '';
    if (text.startsWith('@')) return '';
    return text.slice(0, MAX_DESCRIPTION_LENGTH);
  };

  const extractDescriptionFromManifest = (result) => {
    const wantedNames = [
      'store_description',
      'storeDescription',
      'de.solvex.description',
      'de.solvex.store_description',
      'io.solvex.description',
      'io.solvex.store_description',
    ].map((name) => name.toLowerCase());

    const metaData = collectManifestMetaData(result);
    for (const item of metaData) {
      const name = String(item.name || item.key || '').toLowerCase();
      if (!wantedNames.includes(name)) continue;
      const rawValue = item.value ?? item.resource ?? item.text ?? item.content ?? '';
      const normalized = normalizeExtractedDescription(Array.isArray(rawValue) ? rawValue.join('\n') : rawValue);
      if (normalized) return normalized;
    }

    // Bewusst kein findNestedValue-Rückfall wie beim Changelog: `description`
    // ist im Manifest-Baum ein zu häufiger Schlüssel, und ein Treffer aus einer
    // fremden Ecke landete sonst als Beschreibung im Store.
    return '';
  };

  const readDescriptionFileFromApk = async (parser) => {
    const entryPatterns = [
      /^assets\/store-description\.(?:txt|md)$/i,
      /^assets\/description\.(?:txt|md)$/i,
      /^res\/raw\/store_description\.(?:txt|md)$/i,
    ];

    for (const pattern of entryPatterns) {
      try {
        const content = await parser.parser?.getEntry?.(pattern);
        const normalized = normalizeExtractedDescription(bufferToText(content));
        if (normalized) return normalized;
      } catch {
        // Nicht jede APK bringt eine Beschreibung mit.
      }
    }

    return '';
  };

  // Ein Icon ist nur brauchbar, wenn der Browser es auch darstellen kann und es
  // groß genug ist. Ein Launcher-Icon aus einer adaptiven XML-Ressource kommt
  // als unlesbarer Rest an; das fällt erst hier auf.
  const ensureUsableIconFile = async (file) => {
    if (!ICON_TYPES.includes(file.type)) return null;
    try {
      const image = await loadImage(file);
      if (image.width < MIN_ICON_SIZE || image.height < MIN_ICON_SIZE) return null;
      return file;
    } catch {
      return null;
    }
  };

  const dataUrlToFile = async (dataUrl, fileName) => {
    try {
      const blob = await (await fetch(dataUrl)).blob();
      if (!blob || !blob.size) return null;
      return new File([blob], fileName, { type: blob.type || 'image/png' });
    } catch {
      return null;
    }
  };

  // Erste Wahl ist das mitgelieferte Store-Icon: Es ist quadratisch, groß und
  // vom Entwickler gewollt. Nur wenn es fehlt, wird das Launcher-Icon genommen,
  // das der Parser aus dem Manifest löst.
  const readIconFromApk = async (parser, result, entryNames) => {
    const assetName = entryNames.find((name) => ICON_ASSET_PATTERN.test(name.toLowerCase()));
    if (assetName) {
      const rule = assetName.toLowerCase();
      try {
        const entries = await parser.parser.getEntries([rule], 'blob');
        const blob = entries?.[rule];
        if (blob && blob.size) {
          const fileName = assetName.slice(assetName.lastIndexOf('/') + 1);
          const file = new File([blob], fileName, { type: imageTypeFromName(fileName) });
          const usable = await ensureUsableIconFile(file);
          if (usable) return { file: usable, hash: await hashBlob(blob), source: 'asset' };
        }
      } catch {
        // Weiter mit dem Launcher-Icon.
      }
    }

    const launcherIcon = typeof result.icon === 'string' && result.icon.startsWith('data:image/')
      ? result.icon
      : '';
    if (!launcherIcon) return null;
    const file = await dataUrlToFile(launcherIcon, 'store-icon.png');
    if (!file) return null;
    const usable = await ensureUsableIconFile(file);
    if (!usable) return null;
    return { file: usable, hash: await hashBlob(usable), source: 'launcher' };
  };

  const readApkMetadata = async (file) => {
    const AppInfoParser = await loadApkParser();
    const parser = new AppInfoParser(file);
    const result = await parser.parse();
    const packageName = result.package || result.packageName || result.manifest?.package || '';
    const version = result.versionName || result.version || result.manifest?.versionName || '';
    const versionCode = Number(result.versionCode || result.manifest?.versionCode || 0);
    const label = result.application?.label || result.label || result.name || file.name.replace(/\.apk$/i, '');
    const publisherId = findNestedValue(result, [
      'publisherId',
      'publisher_id',
      'publisher-id',
      'de.solvex.publisher_id',
      'de.solvex.publisherId',
      'io.solvex.publisher_id',
      'io.solvex.publisherId',
    ]);
    const manifestChangelog = extractChangelogFromManifest(result);
    const fileChangelog = manifestChangelog ? '' : await readChangelogFileFromApk(parser);
    const manifestDescription = extractDescriptionFromManifest(result);
    const fileDescription = manifestDescription ? '' : await readDescriptionFileFromApk(parser);
    // Die Einträge nur einmal auflisten: Screenshots und Icon greifen auf
    // dieselbe Liste zu, und das Entpacken des Verzeichnisses ist der teure Teil.
    const entryNames = await listApkEntryNames(parser);
    const screenshots = await readScreenshotsFromApk(parser, entryNames);
    const storeIcon = await readIconFromApk(parser, result, entryNames);
    return {
      screenshots,
      storeIcon,
      raw: result,
      appName: typeof label === 'string' && !label.startsWith('@') ? label : file.name.replace(/\.apk$/i, ''),
      packageName,
      publisherId,
      version,
      versionCode,
      changelog: manifestChangelog || fileChangelog,
      description: manifestDescription || fileDescription,
      category: inferCategory(`${label} ${packageName}`),
    };
  };

  // Dateien eines Bereichs gehören nicht in `apks`/`icons`/`screenshots`: Dort
  // darf jedes angemeldete Konto lesen. Der Zielordner richtet sich deshalb nach
  // dem Bereich des Eintrags, und zwar über die Referenz - der Upload läuft über
  // mehrere await-Schritte, in denen die Closure einen alten Stand festhielte.
  const uploadFolderFor = (kind) => storageFolderForArea(formDataRef.current.areaId, kind);

  const uploadFileAsync = (file, folder, onProgress) => new Promise((resolve, reject) => {
    uploadFile(file, folder, onProgress, resolve, reject);
  });

  const createCanvasContext = (width, height) => {
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext('2d', { alpha: true, willReadFrequently: true });
    if (!context) throw new Error('Canvas konnte nicht erstellt werden.');
    context.clearRect(0, 0, width, height);
    context.imageSmoothingEnabled = true;
    context.imageSmoothingQuality = 'high';
    return { canvas, context };
  };

  const trimFullyTransparentPixels = (context, width, height) => {
    const imageData = context.getImageData(0, 0, width, height);
    const { data } = imageData;

    for (let index = 0; index < data.length; index += 4) {
      if (data[index + 3] <= TRANSPARENT_ALPHA_THRESHOLD) {
        data[index] = 0;
        data[index + 1] = 0;
        data[index + 2] = 0;
        data[index + 3] = 0;
      }
    }

    context.putImageData(imageData, 0, 0);
  };

  const drawHighQualityImage = (sourceCanvas, crop, targetContext, target) => {
    let currentCanvas = sourceCanvas;
    let currentWidth = crop.width;
    let currentHeight = crop.height;
    let sourceX = Math.round(crop.x);
    let sourceY = Math.round(crop.y);

    const targetWidth = Math.round(target.width);
    const targetHeight = Math.round(target.height);
    const targetX = Math.round(target.x);
    const targetY = Math.round(target.y);

    // Schrittweise Verkleinerung (Mip-Mapping) für saubere Kanten bei großen Bildern
    while (currentWidth > targetWidth * 2) {
      const nextWidth = Math.floor(currentWidth * 0.5);
      const nextHeight = Math.floor(currentHeight * 0.5);
      const { canvas: nextCanvas, context: nextContext } = createCanvasContext(nextWidth, nextHeight);

      nextContext.imageSmoothingEnabled = true;
      nextContext.imageSmoothingQuality = 'high';
      nextContext.drawImage(currentCanvas, sourceX, sourceY, currentWidth, currentHeight, 0, 0, nextWidth, nextHeight);

      currentCanvas = nextCanvas;
      currentWidth = nextWidth;
      currentHeight = nextHeight;
      sourceX = 0;
      sourceY = 0;
    }

    // Finaler Render-Pass: Wenn wir fast bei Zielgröße sind, Schärfe priorisieren
    const isVeryClose = Math.abs(currentWidth - targetWidth) < 5;

    targetContext.imageSmoothingEnabled = !isVeryClose; // Glättung aus, wenn fast identisch
    if (targetContext.imageSmoothingEnabled) {
      targetContext.imageSmoothingQuality = 'high';
    }

    targetContext.drawImage(
      currentCanvas,
      sourceX,
      sourceY,
      currentWidth,
      currentHeight,
      targetX,
      targetY,
      targetWidth,
      targetHeight
    );
  };

  const applySharpen = (context, width, height, amount = 0.4) => {
    const imageData = context.getImageData(0, 0, width, height);
    const data = imageData.data;
    const output = new Uint8ClampedArray(data);

    // Korrigierter Sharpen Kernel (Summe muss 1 ergeben)
    const k = amount;
    // Mitte: 1 + 4*k, Kanten: -k
    const center = 1 + 4 * k;
    const edge = -k;

    for (let y = 1; y < height - 1; y++) {
      for (let x = 1; x < width - 1; x++) {
        const i = (y * width + x) * 4;
        for (let c = 0; c < 3; c++) { // R, G, B
          const idx = i + c;
          // Standard 3x3 Schärfung
          const val = data[idx] * center
                    + (data[idx - 4] + data[idx + 4] + data[idx - width * 4] + data[idx + width * 4]) * edge;
          output[idx] = val;
        }
        output[i + 3] = data[i + 3]; // Alpha exakt beibehalten
      }
    }
    context.putImageData(new ImageData(output, width, height), 0, 0);
  };

  const normalizeIconImage = async (image, fileName) => {
    const sourceWidth = image.naturalWidth || image.width;
    const sourceHeight = image.naturalHeight || image.height;
    console.log(`[Icon-Vorschau] Verarbeite ${fileName}: ${sourceWidth}x${sourceHeight}px`);

    const { canvas: sourceCanvas, context: sourceContext } = createCanvasContext(sourceWidth, sourceHeight);
    sourceContext.drawImage(image, 0, 0, sourceWidth, sourceHeight);

    const imageData = sourceContext.getImageData(0, 0, sourceWidth, sourceHeight);
    const { data, width, height } = imageData;

    let minX = width;
    let minY = height;
    let maxX = -1;
    let maxY = -1;

    console.log('[Icon-Vorschau] Suche Bildgrenzen (optimiert)...');

    // Optimierter Scan: Nur Pixel mit Alpha > 8 finden
    // Wir scannen von allen 4 Seiten, um den Begrenzungsrahmen (Bounding Box) zu finden

    // Top-Edge
    let found = false;
    for (let y = 0; y < height && !found; y++) {
      for (let x = 0; x < width; x++) {
        if (data[(y * width + x) * 4 + 3] > 8) {
          minY = y;
          found = true;
          break;
        }
      }
    }

    // Bottom-Edge
    found = false;
    for (let y = height - 1; y >= 0 && !found; y--) {
      for (let x = 0; x < width; x++) {
        if (data[(y * width + x) * 4 + 3] > 8) {
          maxY = y;
          found = true;
          break;
        }
      }
    }

    // Left-Edge
    found = false;
    for (let x = 0; x < width && !found; x++) {
      for (let y = 0; y < height; y++) {
        if (data[(y * width + x) * 4 + 3] > 8) {
          minX = x;
          found = true;
          break;
        }
      }
    }

    // Right-Edge
    found = false;
    for (let x = width - 1; x >= 0 && !found; x--) {
      for (let y = 0; y < height; y++) {
        if (data[(y * width + x) * 4 + 3] > 8) {
          maxX = x;
          found = true;
          break;
        }
      }
    }

    if (maxX < minX || maxY < minY) {
      throw new Error('Icon enthält keine sichtbaren Pixel.');
    }

    const cropWidth = maxX - minX + 1;
    const cropHeight = maxY - minY + 1;
    const scale = Math.max(NORMALIZED_ICON_SIZE / cropWidth, NORMALIZED_ICON_SIZE / cropHeight);
    const drawWidth = Math.round(cropWidth * scale);
    const drawHeight = Math.round(cropHeight * scale);
    const drawX = Math.round((NORMALIZED_ICON_SIZE - drawWidth) / 2);
    const drawY = Math.round((NORMALIZED_ICON_SIZE - drawHeight) / 2);

    const { canvas: targetCanvas, context: targetContext } = createCanvasContext(
      NORMALIZED_ICON_SIZE,
      NORMALIZED_ICON_SIZE
    );
    drawHighQualityImage(
      sourceCanvas,
      { x: minX, y: minY, width: cropWidth, height: cropHeight },
      targetContext,
      { x: drawX, y: drawY, width: drawWidth, height: drawHeight }
    );
    trimFullyTransparentPixels(targetContext, NORMALIZED_ICON_SIZE, NORMALIZED_ICON_SIZE);

    // Schärfe-Filter anwenden für extra Klarheit
    // Bei kleinen Quellbildern wenden wir den Filter zweimal an oder erhöhen die Stärke
    const sharpenAmount = cropWidth < 128 ? 0.6 : 0.45;
    applySharpen(targetContext, NORMALIZED_ICON_SIZE, NORMALIZED_ICON_SIZE, sharpenAmount);

    const normalizedBlob = await new Promise((resolve, reject) => {
      targetCanvas.toBlob((blob) => {
        if (blob) resolve(blob);
        else reject(new Error('Icon konnte nicht normalisiert werden.'));
      }, 'image/png');
    });

    return new File([normalizedBlob], `${fileName}.png`, { type: 'image/png' });
  };

  const normalizeStoredIcon = async (iconUrl, fileName) => {
    const iconBlob = await downloadStorageUrlAsBlob(iconUrl);
    const image = await loadImage(new File([iconBlob], `${fileName}.png`, { type: iconBlob.type || 'image/png' }));
    return normalizeIconImage(image, fileName);
  };

  const loadImage = (file) => new Promise((resolve, reject) => {
    const url = typeof file === 'string' ? file : URL.createObjectURL(file);
    const image = new Image();
    image.crossOrigin = 'anonymous';

    const timeout = setTimeout(() => {
      image.onload = null;
      image.onerror = null;
      if (typeof file !== 'string') URL.revokeObjectURL(url);
      reject(new Error('Bild-Lade-Timeout (10 Sek.).'));
    }, 10000);

    image.onload = () => {
      clearTimeout(timeout);
      if (typeof file !== 'string') URL.revokeObjectURL(url);
      resolve(image);
    };
    image.onerror = () => {
      clearTimeout(timeout);
      if (typeof file !== 'string') URL.revokeObjectURL(url);
      reject(new Error(`${typeof file === 'string' ? 'Icon' : file.name} konnte nicht geladen werden.`));
    };
    image.src = url;
  });

  const compressScreenshot = async (file) => {
    if (!SCREENSHOT_TYPES.includes(file.type)) {
      throw new Error(`${file.name} wird nicht unterstützt. Erlaubt sind JPG, PNG und WEBP.`);
    }

    const image = await loadImage(file);
    const scale = Math.min(1, MAX_SCREENSHOT_WIDTH / image.width, MAX_SCREENSHOT_HEIGHT / image.height);
    const width = Math.max(1, Math.round(image.width * scale));
    const height = Math.max(1, Math.round(image.height * scale));
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const context = canvas.getContext('2d', { alpha: file.type === 'image/png' });
    if (!context) throw new Error(`${file.name} konnte nicht verarbeitet werden.`);
    context.drawImage(image, 0, 0, width, height);

    const outputType = file.type === 'image/png' ? 'image/png' : 'image/webp';
    const blob = await new Promise((resolve, reject) => {
      canvas.toBlob((nextBlob) => {
        if (nextBlob) resolve(nextBlob);
        else reject(new Error(`${file.name} konnte nicht komprimiert werden.`));
      }, outputType, 0.84);
    });

    const extension = outputType === 'image/png' ? 'png' : 'webp';
    return new File([blob], file.name.replace(/\.[^.]+$/, `.${extension}`), { type: outputType });
  };

  const handleFileUpload = async (e, type) => {
    const files = Array.from(e.target.files || []);
    e.target.value = '';
    if (files.length === 0) return;

    if (type === 'screenshot') {
      await handleScreenshotUpload(files);
      return;
    }

    const file = files[0];

    if (type === 'apk') {
      await handleApkUpload(file, false);
      return;
    }
    if (type === 'wearApk') {
      await handleApkUpload(file, true);
      return;
    }

    startUploadTask(type);
    const folder = uploadFolderFor(
      type === 'apk' || type === 'wearApk' ? 'apks' : type === 'icon' ? 'icons' : 'screenshots'
    );
    let uploadFileToStore = file;

    // Wir entfernen die automatische Normalisierung beim Upload.
    // Das Icon wird nun 1:1 hochgeladen.
    try {
      if (type === 'icon') ensureIconFile(uploadFileToStore);
    } catch (err) {
      setError('Upload fehlgeschlagen: ' + err.message);
      finishUploadTask(type);
      return;
    }

    uploadFile(
      uploadFileToStore,
      folder,
      (progress) => {
        setUploadProgress(progress);
        updateUploadTask(type, progress);
      },
      (url) => {
        if (type === 'screenshot') {
          setFormData(prev => ({ ...prev, screenshots: [...prev.screenshots, url] }));
        } else {
          // Der Hash gehört zum Bild aus der APK. Wird von Hand ein anderes
          // hochgeladen, muss er weg, sonst hielte der nächste APK-Upload das
          // fremde Icon für seines und ließe es liegen.
          setFormData(prev => ({
            ...prev,
            [type === 'apk' ? 'apkUrl' : type === 'wearApk' ? 'wearApkUrl' : 'iconUrl']: url,
            ...(type === 'icon' ? { iconHash: '' } : {}),
          }));
        }
        finishUploadTask(type);
        setUploadProgress(0);
      },
      (err) => {
        setError('Upload fehlgeschlagen: ' + err.message);
        finishUploadTask(type);
      }
    );
  };

  const normalizeManualIcon = async (file) => {
    const baseName = file.name.replace(/\.[^.]+$/, '').replace(/[^a-z0-9._-]+/gi, '_') || 'manual_icon';
    const image = await loadImage(file);
    return normalizeIconImage(image, baseName);
  };

  const handleApkUpload = async (file, isWear = false) => {
    const type = isWear ? 'wearApk' : 'apk';
    startUploadTask(type);
    setIsReadingApk(true);
    setError(null);
    setUploadProgress(0);
    let previousChangelog = formData.changelog;

    try {
      ensureApkFile(file);
      updateUploadTask(type, 3, 'APK wird gelesen...');
      const metadata = await readApkMetadata(file);
      if (!metadata.packageName || !metadata.version || !metadata.versionCode) {
        throw new Error('Package Name, Version oder Version Code konnten nicht vollständig aus der APK gelesen werden.');
      }
      if (!isWear && editId && formData.packageName && metadata.packageName !== formData.packageName) {
        throw new Error(`Diese APK gehört zu "${metadata.packageName}", dieser Eintrag aber zu "${formData.packageName}". Bitte die passende APK wählen oder eine neue App anlegen.`);
      }
      if (!editId) {
        const existingApp = await findAppByPackageName(metadata.packageName, file.name, isWear);
        if (existingApp && !canEditApp(existingApp)) {
          throw new Error(`Für "${metadata.packageName}" existiert bereits ein App-Eintrag. Nur Admins dürfen ihn ersetzen.`);
        }
        if (existingApp) {
          previousChangelog = existingApp.changelog || '';
          handleOpen(existingApp);
          formDataRef.current = existingApp;
        }
      }

      setApkMetadata(metadata);
      setFormData(prev => {
        if (isWear) {
          return {
            ...prev,
            wearPackageName: metadata.packageName,
            wearVersion: metadata.version,
            wearVersionCode: metadata.versionCode,
          };
        }
        if (editId) {
          return {
            ...prev,
            version: metadata.version,
            versionCode: metadata.versionCode,
          };
        }
        return {
          ...prev,
          appName: prev.appName || metadata.appName,
          packageName: metadata.packageName,
          publisherId: prev.publisherId || resolvePublisherIdentity().publisherId || metadata.publisherId || '',
          publisherName: prev.publisherName || resolvePublisherName(),
          version: metadata.version,
          versionCode: metadata.versionCode,
          category: metadata.category || prev.category,
        };
      });
      setIsReadingApk(false);

      const folder = uploadFolderFor('apks'); // Handy und Watch teilen sich den Ordner
      const url = await uploadFileAsync(file, folder, (progress) => {
        setUploadProgress(progress);
        updateUploadTask(type, progress, 'APK wird hochgeladen...');
      });
      setFormData(prev => ({
        ...prev,
        [isWear ? 'wearApkUrl' : 'apkUrl']: url,
        [isWear ? 'wearApkFileName' : 'apkFileName']: file.name,
        ...(isWear ? { wearPackageName: metadata.packageName } : {}),
        changelog: isWear
          ? previousChangelog || prev.changelog
          : createChangelogSuggestion(metadata, previousChangelog || prev.changelog),
        // Bringt die Handy-APK eine Beschreibung mit, ist sie die Quelle und
        // ersetzt den bisherigen Text. Bringt sie keine, bleibt der Eintrag
        // stehen – sonst leerte eine APK ohne Asset einen gepflegten Text. Die
        // Watch-APK zählt hier nicht: Maßgeblich ist die Handy-Fassung.
        description: (!isWear && metadata.description) || prev.description,
      }));
      const screenshotOutcome = await applyApkScreenshots(metadata.screenshots);
      const screenshotHint = {
        none: ' Keine Screenshots in der APK gefunden.',
        unchanged: ' Screenshots sind unverändert und bleiben liegen.',
        replaced: ` ${metadata.screenshots.length} Screenshots aus der APK übernommen.`,
      }[screenshotOutcome] || '';
      const iconOutcome = await applyApkIcon(metadata.storeIcon, isWear);
      const iconHint = {
        none: ' Kein brauchbares Icon in der APK gefunden, das bisherige bleibt.',
        unchanged: ' Icon ist unverändert und bleibt liegen.',
        asset: ' Icon aus der APK übernommen.',
        launcher: ' Kein store-icon in der APK, deshalb das Launcher-Icon übernommen.',
      }[iconOutcome] || '';
      const descriptionHint = isWear
        ? ''
        : (metadata.description
          ? ' Beschreibung wurde aus der APK übernommen.'
          : ' Keine Beschreibung in der APK gefunden.');
      setSuccess(`${isWear ? 'Watch' : 'Handy'} APK wurde analysiert und hochgeladen.${metadata.changelog ? ' Changelog wurde aus der APK übernommen.' : ' Kein Changelog in der APK gefunden.'}${descriptionHint}${screenshotHint}${iconHint}`);
    } catch (err) {
      setError('APK konnte nicht verarbeitet werden: ' + translateApkError(err));
    } finally {
      setIsReadingApk(false);
      finishUploadTask(type);
      setUploadProgress(0);
    }
  };

  // Screenshots aus der APK sind die führende Quelle: Bringt eine APK Bilder
  // mit, ersetzen sie die Reihe des Eintrags vollständig. Von Hand lädt niemand
  // mehr etwas hoch, deshalb darf kein Rest aus früheren Uploads stehen bleiben.
  // Bringt eine APK keine Bilder mit, bleibt die vorhandene Reihe unangetastet –
  // sonst löschte eine Watch-APK die Screenshots der Handy-App.
  const applyApkScreenshots = async (apkScreenshots) => {
    if (!apkScreenshots || apkScreenshots.length === 0) return 'none';

    const nextHashes = apkScreenshots.map((screenshot) => screenshot.hash);
    const currentHashes = formDataRef.current.screenshotHashes || [];
    const currentUrls = formDataRef.current.screenshots || [];
    const unchanged = currentUrls.length === nextHashes.length
      && currentHashes.length === nextHashes.length
      && currentHashes.every((hash, index) => hash === nextHashes[index]);
    if (unchanged) return 'unchanged';

    startUploadTask('screenshot');
    try {
      const urls = [];
      for (let index = 0; index < apkScreenshots.length; index += 1) {
        updateUploadTask(
          'screenshot',
          (index / apkScreenshots.length) * 100,
          `${index + 1} von ${apkScreenshots.length}`
        );
        const compressed = await compressScreenshot(apkScreenshots[index].file);
        urls.push(await uploadFileAsync(compressed, uploadFolderFor('screenshots'), () => {}));
      }

      // Erst umstellen, dann aufräumen: Die abgelösten Dateien werden nicht hier
      // gelöscht, sondern erst nach dem Speichern. Bricht der Dialog vorher ab,
      // zeigte der gespeicherte Eintrag sonst auf gelöschte Bilder.
      supersededAssetsRef.current = [...supersededAssetsRef.current, ...currentUrls];
      setFormData((prev) => ({ ...prev, screenshots: urls, screenshotHashes: nextHashes }));
      return 'replaced';
    } finally {
      finishUploadTask('screenshot');
    }
  };

  // Dasselbe Vorgehen wie bei den Screenshots, nur für ein einzelnes Bild:
  // Bringt die APK eines mit, ersetzt es das bisherige; bringt sie keines,
  // bleibt das vorhandene liegen. Der Hash verhindert, dass jeder Upload
  // dieselbe Datei ein weiteres Mal in den Speicher legt.
  const applyApkIcon = async (apkIcon, isWear = false) => {
    if (!apkIcon) return 'none';
    // Das Launcher-Icon einer Watch-APK ist das Icon der Uhr-App und nicht das
    // des Eintrags. Nur ein ausdrücklich mitgeliefertes store-icon zählt hier,
    // sonst überschriebe eine Watch-APK das Bild der Handy-App.
    if (isWear && apkIcon.source === 'launcher') return 'none';
    const currentUrl = formDataRef.current.iconUrl || '';
    if (currentUrl && formDataRef.current.iconHash === apkIcon.hash) return 'unchanged';

    startUploadTask('icon');
    try {
      const url = await uploadFileAsync(apkIcon.file, uploadFolderFor('icons'), (progress) => {
        updateUploadTask('icon', progress, 'Icon wird übernommen...');
      });
      if (currentUrl) supersededAssetsRef.current = [...supersededAssetsRef.current, currentUrl];
      setFormData((prev) => ({ ...prev, iconUrl: url, iconHash: apkIcon.hash }));
      return apkIcon.source;
    } finally {
      finishUploadTask('icon');
    }
  };

  const handleScreenshotUpload = async (files) => {
    startUploadTask('screenshot');
    setUploadProgress(0);
    setError(null);

    const queueItems = files.map((file, index) => ({
      id: `${Date.now()}_${index}_${file.name}`,
      name: file.name,
      previewUrl: URL.createObjectURL(file),
      status: 'Wird geprüft...',
      progress: 0,
    }));
    setScreenshotQueue(prev => [...prev, ...queueItems]);

    try {
      const uploadedUrls = [];
      for (let index = 0; index < files.length; index += 1) {
        const originalFile = files[index];
        const queueId = queueItems[index].id;
        setScreenshotQueue(prev => prev.map(item => item.id === queueId ? { ...item, status: 'Wird komprimiert...' } : item));
        const compressedFile = await compressScreenshot(originalFile);
        setScreenshotQueue(prev => prev.map(item => item.id === queueId ? { ...item, status: 'Wird hochgeladen...' } : item));
        const url = await uploadFileAsync(compressedFile, uploadFolderFor('screenshots'), (progress) => {
          const overallProgress = ((index + progress / 100) / files.length) * 100;
          setUploadProgress(overallProgress);
          updateUploadTask('screenshot', overallProgress, `${index + 1} von ${files.length}`);
          setScreenshotQueue(prev => prev.map(item => item.id === queueId ? { ...item, progress, status: `${Math.round(progress)} %` } : item));
        });
        uploadedUrls.push(url);
        setScreenshotQueue(prev => prev.map(item => item.id === queueId ? { ...item, progress: 100, status: 'Fertig' } : item));
      }
      setFormData(prev => ({
        ...prev,
        screenshots: [...prev.screenshots, ...uploadedUrls],
        // Von Hand hochgeladene Bilder haben keinen Hash aus einer APK. Der
        // leere Eintrag hält die beiden Reihen gleich lang und sorgt dafür,
        // dass der nächste APK-Upload den Unterschied bemerkt.
        screenshotHashes: [...(prev.screenshotHashes || []), ...uploadedUrls.map(() => '')],
      }));
    } catch (err) {
      setError('Screenshot-Upload fehlgeschlagen: ' + err.message);
    } finally {
      queueItems.forEach(item => URL.revokeObjectURL(item.previewUrl));
      setTimeout(() => setScreenshotQueue(prev => prev.filter(item => !queueItems.some(queueItem => queueItem.id === item.id))), 900);
      finishUploadTask('screenshot');
      setUploadProgress(0);
    }
  };

  const removeScreenshot = async (url) => {
    setFormData(prev => {
      const index = prev.screenshots.indexOf(url);
      if (index < 0) return prev;
      return {
        ...prev,
        screenshots: prev.screenshots.filter((_, position) => position !== index),
        screenshotHashes: (prev.screenshotHashes || []).filter((_, position) => position !== index),
      };
    });
    try {
      await deleteAssetUrl(url);
      setSuccess('Screenshot wurde entfernt.');
    } catch (err) {
      setError('Screenshot wurde aus dem Formular entfernt, konnte aber im Speicher nicht gelöscht werden: ' + err.message);
    }
  };

  const moveScreenshot = (fromIndex, toIndex) => {
    setFormData(prev => {
      if (toIndex < 0 || toIndex >= prev.screenshots.length) return prev;
      const screenshots = [...prev.screenshots];
      const [item] = screenshots.splice(fromIndex, 1);
      screenshots.splice(toIndex, 0, item);
      const screenshotHashes = [...(prev.screenshotHashes || [])];
      const [movedHash] = screenshotHashes.splice(fromIndex, 1);
      screenshotHashes.splice(toIndex, 0, movedHash ?? '');
      return { ...prev, screenshots, screenshotHashes };
    });
  };

  const handleScreenshotDrop = (targetIndex) => {
    if (draggedScreenshotIndex === null || draggedScreenshotIndex === targetIndex) {
      setDraggedScreenshotIndex(null);
      return;
    }
    moveScreenshot(draggedScreenshotIndex, targetIndex);
    setDraggedScreenshotIndex(null);
  };

  const savePayload = async (payload) => {
    setSaving(true);
    try {
      if (!editId) {
        const existingApp = await findAppByPackageName(payload.packageName);
        if (existingApp) {
          if (!canEditApp(existingApp)) {
            throw new Error('Nur Admins dürfen bestehende Apps ersetzen.');
          }
          setPendingSaveData(payload);
          setReplaceTarget(existingApp);
          return;
        }
      }

      const appToSave = apps.find(a => a.id === editId);
      if (editId && appToSave && !canEditApp(appToSave)) {
        throw new Error('Nur Admins dürfen Apps ändern.');
      }

      const saved = await saveApp(payload, editId);
      const failedCleanups = saved.cleanupPending ? 1 : 0;
      supersededAssetsRef.current = [];
      setSuccess(
        (editId ? 'Änderungen wurden gespeichert.' : 'App wurde veröffentlicht.')
        + (failedCleanups > 0
          ? ` ${failedCleanups} ersetzte Dateien konnten nicht gelöscht werden; der Aufräumlauf holt sie nach.`
          : '')
      );
      handleClose();
    } catch (err) {
      setError(translateErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  // Solange die Bereiche noch nicht geladen sind, bleibt der bisher gespeicherte
  // Name stehen, statt ihn zu leeren.
  const resolveAreaName = () => {
    if (!formData.areaId) return '';
    const match = appAreas.find(area => area.id === formData.areaId);
    return match ? match.name : (formData.areaName || '');
  };

  const createSavePayload = () => ({
    ...formData,
    areaId: formData.areaId || PUBLIC_AREA_ID,
    areaName: resolveAreaName(),
    // Ältere Handy-APKs erwarten dieses Feld für die Watch-Installation.
    watchOnly: Boolean(formData.wearApkUrl && formData.wearApkUrl !== 'pending'),
    // Einzige Stelle, durch die jeder Speichervorgang läuft – auch der
    // Ersetzen-Dialog. Der Schnitt gehört deshalb hierher und nicht allein in
    // den APK-Upload, der nur einen von mehreren Wegen abdeckt.
    changelog: limitChangelogEntries(formData.changelog),
    publisherId: resolvePublisherId(),
    publisherName: resolvePublisherName(),
    packageName: formData.packageName.trim(),
    versionCode: parseInt(formData.versionCode) || 0,
    wearVersionCode: parseInt(formData.wearVersionCode) || 0,
    releaseDate: Date.now()
  });

  const handleSubmit = async () => {
    const payload = createSavePayload();
    await savePayload(payload);
  };

  const handleReplaceClose = (_, reason) => {
    if (reason === 'backdropClick') return;
    if (saving) return;
    setReplaceTarget(null);
    setPendingSaveData(null);
    setDeleteOldAssetsOnReplace(true);
  };

  const handleReplaceConfirm = async () => {
    if (!replaceTarget || !pendingSaveData) return;
    setSaving(true);
    try {
      const storageResults = await replaceApp(replaceTarget, pendingSaveData);
      const failedCleanupCount = countStorageCleanupFailures(storageResults);
      setSuccess(`${replaceTarget.appName} wurde durch die neue Version ersetzt.${storageCleanupHint(failedCleanupCount)}`);
      handleReplaceClose();
      handleClose();
    } catch (err) {
      setError('Fehler beim Ersetzen: ' + err.message);
    } finally {
      setSaving(false);
    }
  };

  // Besitz bleibt für Sortierung und Statistik sichtbar, nicht für Berechtigungen.
  const isOwnedByCurrentUser = (app) => Boolean(app && (
    (currentUser?.uid && app.ownerUid === currentUser.uid) ||
    (currentUser?.email && app.ownerEmail?.toLowerCase().trim() === currentUser.email.toLowerCase().trim())
  ));

  const canDeleteApp = (app) => Boolean(isAdmin && app);

  const canEditApp = (app) => Boolean(isAdmin && app);

  const editableAppsWithIcons = apps.filter((app) => app.iconUrl && canEditApp(app));

  const handleOpenIconReview = () => {
    if (editableAppsWithIcons.length === 0) {
      setSuccess('Es gibt keine vorhandenen Icons zum Normalisieren.');
      return;
    }

    setIconReviewSelectedIds(editableAppsWithIcons.map((app) => app.id));
    setIconReviewItems([]);
    setIconReviewOpen(true);
    setError(null);
  };

  const handleCloseIconReview = (_, reason) => {
    if (reason === 'backdropClick') return;
    if (normalizingIcons || generatingIconReview) return;
    iconReviewItems.forEach((item) => {
      if (item.previewUrl) URL.revokeObjectURL(item.previewUrl);
    });
    setIconReviewItems([]);
    setIconReviewOpen(false);
  };

  const toggleIconReviewSelection = (appId) => {
    setIconReviewSelectedIds(prev => (
      prev.includes(appId)
        ? prev.filter((id) => id !== appId)
        : [...prev, appId]
    ));
  };

  const generateIconReview = async () => {
    const selectedApps = editableAppsWithIcons.filter((app) => iconReviewSelectedIds.includes(app.id));
    if (selectedApps.length === 0) {
      setError('Bitte wähle mindestens eine App aus.');
      return;
    }

    iconReviewItems.forEach((item) => {
      if (item.previewUrl) URL.revokeObjectURL(item.previewUrl);
    });
    setIconReviewItems([]);
    setGeneratingIconReview(true);
    startUploadTask('normalizeIcons', 'Icon-Vorschau');
    setError(null);

    const reviewItems = [];
    console.log(`[Icon-Vorschau] Starte Generierung für ${selectedApps.length} Apps`);

    for (let index = 0; index < selectedApps.length; index += 1) {
      const app = selectedApps[index];
      let item;
      try {
        const progress = ((index + 0.1) / selectedApps.length) * 100;
        updateUploadTask('normalizeIcons', progress, `${index + 1} von ${selectedApps.length}`);

        console.log(`[Icon-Vorschau] Lade Icon für ${app.appName || app.packageName}...`);
        const baseName = (app.packageName || app.appName || app.id || 'app_icon')
          .replace(/[^a-z0-9._-]+/gi, '_')
          .replace(/^_+|_+$/g, '') || 'app_icon';

        const iconFile = await normalizeStoredIcon(app.iconUrl, `${baseName}_icon`);
        console.log(`[Icon-Vorschau] Fertig: ${app.appName}`);

        item = {
          app,
          iconFile,
          previewUrl: URL.createObjectURL(iconFile),
          selected: true,
        };
      } catch (iconError) {
        console.error(`[Icon-Vorschau] Fehler bei ${app.appName}:`, iconError);
        item = {
          app,
          iconFile: null,
          previewUrl: '',
          selected: false,
          error: iconError?.message || 'Icon konnte nicht geladen werden.',
        };
      }
      reviewItems.push(item);
      setIconReviewItems(prev => [...prev, item]);
    }

    updateUploadTask('normalizeIcons', 100, `${selectedApps.length} von ${selectedApps.length}`);
    setIconReviewSelectedIds(reviewItems.filter((item) => item.iconFile).map((item) => item.app.id));
    setGeneratingIconReview(false);
    finishUploadTask('normalizeIcons');
  };

  const toggleIconReviewItem = (appId) => {
    setIconReviewItems(prev => prev.map((item) => (
      item.app.id === appId && item.iconFile
        ? { ...item, selected: !item.selected }
        : item
    )));
  };

  const normalizeExistingIcons = async () => {
    const selectedItems = iconReviewItems.filter((item) => item.selected && item.iconFile);
    if (selectedItems.length === 0) {
      setError('Bitte wähle mindestens einen gerenderten Vorschlag zum Übernehmen aus.');
      return;
    }

    setNormalizingIcons(true);
    startUploadTask('normalizeIcons', UPLOAD_LABELS.normalizeIcons);
    setError(null);
    setUploadProgress(0);

    let normalizedCount = 0;
    const failedApps = [];

    for (const item of selectedItems) {
      const { app, iconFile } = item;
      try {
        const nextIconUrl = await uploadFileAsync(iconFile, 'icons', (progress) => {
          setUploadProgress(progress);
          updateUploadTask('normalizeIcons', ((normalizedCount + progress / 100) / selectedItems.length) * 100, `${normalizedCount + 1} von ${selectedItems.length}`);
        });
        const { id, ...appData } = app;
        await saveApp({ ...appData, iconUrl: nextIconUrl, iconHash: '' }, id);

        if (app.iconUrl && app.iconUrl !== nextIconUrl) {
          try {
            await deleteAssetUrl(app.iconUrl);
          } catch (iconDeleteError) {
            console.warn('Altes Icon konnte nicht gelöscht werden:', iconDeleteError);
          }
        }

        normalizedCount += 1;
      } catch (iconError) {
        failedApps.push(app.appName || app.packageName || app.id);
        console.warn('Icon konnte nicht normalisiert werden:', app, iconError);
      }
    }

    setNormalizingIcons(false);
    finishUploadTask('normalizeIcons');
    setUploadProgress(0);

    if (failedApps.length > 0) {
      setError(`${normalizedCount} Icons wurden normalisiert. Nicht geklappt bei: ${failedApps.join(', ')}`);
    } else {
      setSuccess(`${normalizedCount} vorhandene Icons wurden normalisiert.`);
      handleCloseIconReview();
    }
  };

  const handleRowClick = (app) => {
    if (canEditApp(app)) {
      handleOpen(app);
    }
  };

  const handleDeleteRequest = (app) => {
    setError(null);
    setDeleteConfirmText('');
    setDeleteTarget(app);
  };

  const handleDeleteClose = (_, reason) => {
    if (reason === 'backdropClick') return;
    if (deleting) return;
    setDeleteTarget(null);
    setDeleteConfirmText('');
  };

  const handleDeleteConfirm = async () => {
    if (!deleteTarget || deleteConfirmText !== deleteTarget.appName || !canDeleteApp(deleteTarget)) return;
    setDeleting(true);
    setError(null);
    try {
      const storageResults = await deleteApp(deleteTarget);
      const failedCleanupCount = countStorageCleanupFailures(storageResults);
      setSuccess(`${deleteTarget.appName} wurde gelöscht.${storageCleanupHint(failedCleanupCount)}`);
      handleDeleteClose();
    } catch (err) {
      setError('Fehler beim Löschen: ' + err.message);
    } finally {
      setDeleting(false);
    }
  };

  const handleCleanup = async () => {
    if (!window.confirm('Möchtest du wirklich alle Dateien im Storage löschen, die aktuell keiner App in der App-Liste zugeordnet sind? Dies kann nicht rückgängig gemacht werden.')) {
      return;
    }

    setCleaningUp(true);
    startUploadTask('cleanup', 'Storage-Bereinigung');
    try {
      const result = await cleanupUnusedStorageFiles((progress, detail) => {
        updateUploadTask('cleanup', progress, detail);
      });
      setSuccess(`${result.deletedCount} ungenutzte Dateien wurden gelöscht. ${result.savedSpaceMb} MB Speicher freigegeben.`);
    } catch (err) {
      setError(translateErrorMessage(err));
    } finally {
      setCleaningUp(false);
      finishUploadTask('cleanup');
    }
  };

  const sortedApps = [...apps].sort((a, b) => {
    const aOwned = isOwnedByCurrentUser(a);
    const bOwned = isOwnedByCurrentUser(b);
    if (aOwned && !bOwned) return -1;
    if (!aOwned && bOwned) return 1;
    return (a.appName || '').localeCompare(b.appName || '');
  });

  if (loading) return <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}><CircularProgress /></Box>;

  const cleanupButton = (inHeader = false) => (
    <Stack spacing={0.5} sx={{ width: cleaningUp ? { xs: '100%', sm: 280 } : 'auto', maxWidth: '100%' }}>
      <Button
        variant="text"
        onClick={handleCleanup}
        disabled={cleaningUp}
        size={inHeader ? 'small' : 'large'}
        color="warning"
        sx={{ minHeight: inHeader ? 34 : 44, borderRadius: '6px', px: inHeader ? 1.1 : 2.5, whiteSpace: 'nowrap', fontWeight: 850 }}
      >
        {cleaningUp ? `Speicherpflege · ${uploadTasks.cleanup?.progress ?? 0}%` : 'Speicherpflege'}
      </Button>
      {cleaningUp && (
        <Box role="status" aria-live="polite" aria-atomic="true" sx={{ px: 1 }}>
          <LinearProgress
            variant="determinate"
            value={Math.max(0, Math.min(100, uploadTasks.cleanup?.progress ?? 0))}
            aria-label="Fortschritt der Speicherpflege"
            sx={{ height: 4, borderRadius: 1 }}
          />
          <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 0.5, overflowWrap: 'anywhere' }}>
            {uploadTasks.cleanup?.detail || 'Wird vorbereitet …'}
          </Typography>
        </Box>
      )}
    </Stack>
  );
  const iconReviewButton = (inHeader = false) => (
    <Button
      variant="text"
      onClick={handleOpenIconReview}
      disabled={normalizingIcons || editableAppsWithIcons.length === 0}
      size={inHeader ? 'small' : 'large'}
      sx={{ minHeight: inHeader ? 34 : 44, borderRadius: '6px', px: inHeader ? 1.1 : 2.5, whiteSpace: 'nowrap', fontWeight: 850 }}
    >
      {normalizingIcons ? 'Icons werden optimiert...' : 'Icons optimieren'}
    </Button>
  );
  const addAppButton = (inHeader = false) => (
    <Button
      variant="outlined"
      startIcon={<AddIcon />}
      onClick={() => handleOpen()}
      size={inHeader ? 'small' : 'medium'}
      sx={{
        minHeight: inHeader ? 36 : 40,
        borderRadius: '8px',
        px: inHeader ? 1.35 : 1.75,
        whiteSpace: 'nowrap',
        fontWeight: 850,
        backgroundColor: 'background.paper',
      }}
    >
      Neue App hinzufügen
    </Button>
  );
  const mobileActionButtons = (
    <Stack
      direction={{ xs: 'column', sm: 'row' }}
      spacing={1}
      sx={{ width: { xs: '100%', md: 'auto' } }}
    >
      {addAppButton()}
    </Stack>
  );
  const editableCount = sortedApps.filter((app) => canEditApp(app)).length;
  const ownedCount = sortedApps.filter((app) => isOwnedByCurrentUser(app)).length;
  const statItems = [
    { label: 'Apps im Store', value: apps.length },
    { label: 'Eigene Apps', value: ownedCount },
    { label: 'Bearbeitbar', value: editableCount },
  ];
  return (
    <Box>
      <Box
        sx={{
          pb: 0,
          mb: 3,
          position: 'relative',
        }}
      >
      <Stack
        spacing={1.75}
      >
        <Stack
          direction={{ xs: 'column', lg: 'row' }}
          justifyContent="space-between"
          alignItems={{ xs: 'flex-start', lg: 'center' }}
          spacing={2}
        >
          <Stack spacing={0.65} sx={{ flex: 1, minWidth: 0 }}>
            <Typography variant="h4">
              Apps im Solvex Appstore
            </Typography>
            <Typography variant="body2" sx={{ color: 'text.secondary', maxWidth: 720 }}>
              Verwalte die Apps, die Nutzer im Store sehen. Als Admin kannst du alle Apps hinzufügen, aktualisieren und pflegen.
            </Typography>
          </Stack>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} sx={{ width: { xs: '100%', lg: 'auto' } }}>
            <Box sx={{ display: { xs: 'none', xl: 'block' } }}>{addAppButton(true)}</Box>
            <Box sx={{ display: { xs: 'block', xl: 'none' }, width: '100%' }}>
              {mobileActionButtons}
            </Box>
          </Stack>
        </Stack>

        <Box
          sx={(theme) => ({
            display: 'flex',
            flexDirection: { xs: 'column', lg: 'row' },
            alignItems: { xs: 'stretch', lg: 'center' },
            gap: { xs: 0.75, sm: 1 },
            width: { xs: '100%', lg: 'fit-content' },
            py: 0.7,
            px: 0.8,
            border: '1px solid',
            borderColor: 'divider',
            borderRadius: 2,
            backgroundColor: 'background.paper',
            boxShadow: theme.shadows[1],
          })}
        >
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={{ xs: 0.5, sm: 0 }}
            divider={<Box sx={{ display: { xs: 'none', sm: 'block' }, width: '1px', mx: 0.75, bgcolor: 'divider' }} />}
            sx={{ flex: '0 1 auto', minWidth: 0 }}
          >
            {statItems.map((item) => (
              <Box
                key={item.label}
                sx={{
                  minWidth: { sm: 128, md: 150 },
                  display: 'flex',
                  alignItems: 'center',
                  gap: 0.8,
                  px: { xs: 0.4, sm: 0.65 },
                  py: 0.35,
                }}
              >
                <Typography sx={{ color: 'text.primary', fontSize: '1.22rem', lineHeight: 1, fontWeight: 950 }}>
                  {item.value}
                </Typography>
                <Typography sx={{ color: 'text.secondary', fontSize: '.76rem', fontWeight: 850, whiteSpace: 'nowrap' }}>
                  {item.label}
                </Typography>
              </Box>
            ))}
          </Stack>

        </Box>
      </Stack>
      </Box>

      {error && (
        <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>
          {error}
        </Alert>
      )}

      <Paper
        elevation={0}
        sx={{
          borderRadius: 2,
          overflow: 'hidden',
          backgroundColor: 'background.paper',
          border: '1px solid',
          borderColor: 'divider',
        }}
      >
        <Box
          sx={(theme) => ({
            display: { xs: 'none', lg: 'grid' },
            gridTemplateColumns: 'minmax(520px, 1.35fr) minmax(210px, .55fr) minmax(280px, .75fr) 42px',
            columnGap: 1.5,
            alignItems: 'center',
            px: 2,
            py: 1,
            borderBottom: '1px solid',
            borderColor: 'divider',
            backgroundColor: 'primary.soft',
          })}
        >
          <Typography sx={{ color: 'primary.main', fontSize: '.72rem', fontWeight: 900, textTransform: 'uppercase' }}>App</Typography>
          <Typography sx={{ color: 'primary.main', fontSize: '.72rem', fontWeight: 900, textTransform: 'uppercase' }}>Publisher</Typography>
          <Typography sx={{ color: 'primary.main', fontSize: '.72rem', fontWeight: 900, textTransform: 'uppercase' }}>Details</Typography>
          <Typography sx={{ color: 'primary.main', fontSize: '.72rem', fontWeight: 900, textTransform: 'uppercase' }}>Aktion</Typography>
        </Box>

        {sortedApps.length === 0 ? (
          <Stack alignItems="center" spacing={1.25} sx={{ py: 6, color: 'text.secondary' }}>
            <EmptyIcon />
            <Typography variant="body2">Noch keine App-Einträge vorhanden. Starte mit einer APK und ergänze Beschreibung, Icon und Screenshots.</Typography>
          </Stack>
        ) : (
          sortedApps.map((app, index) => (
            <Box
              key={app.id}
              onClick={() => handleRowClick(app)}
              title={canEditApp(app) ? 'Store-Eintrag bearbeiten' : 'Nur Admins dürfen Apps bearbeiten.'}
              sx={{
                display: 'grid',
                gridTemplateColumns: {
                  xs: '1fr',
                  lg: 'minmax(520px, 1.35fr) minmax(210px, .55fr) minmax(280px, .75fr) 42px',
                },
                gap: { xs: 1.25, lg: 1.5 },
                alignItems: 'center',
                px: { xs: 1.5, md: 2 },
                py: { xs: 1, xl: 1.12 },
                borderBottom: index === sortedApps.length - 1 ? 'none' : '1px solid',
                borderColor: 'divider',
                cursor: canEditApp(app) ? 'pointer' : 'default',
                backgroundColor: index % 2 === 0 ? 'background.paper' : 'background.subtle',
                transition: 'background-color .16s ease',
                '&:hover': {
                  backgroundColor: 'primary.soft',
                },
              }}
            >
              <Stack direction="row" spacing={1.25} alignItems="center" sx={{ minWidth: 0 }}>
                {app.iconUrl ? <Box
                  component="img"
                  src={app.iconUrl}
                  alt={`${app.appName} Icon`}
                  sx={{ ...appIconFrameSx, width: { xs: 48, xl: 50 }, height: { xs: 48, xl: 50 } }}
                /> : <Box
                  role="img"
                  aria-label={`${app.appName || 'App'} Icon`}
                  sx={{ ...appIconFrameSx, width: { xs: 48, xl: 50 }, height: { xs: 48, xl: 50 }, display: 'grid', placeItems: 'center' }}
                ><AndroidIcon color="action" /></Box>}
                <Box sx={{ minWidth: 0 }}>
                  <Typography sx={{ fontWeight: 900, color: 'text.primary', fontSize: '1rem' }} noWrap>
                    {app.appName || 'Unbenannte App'}
                  </Typography>
                  <Typography sx={{ mt: 0.25, color: 'text.secondary', fontSize: '0.82rem', fontFamily: 'monospace' }} noWrap>
                    {app.packageName || 'Kein Package hinterlegt'}
                  </Typography>
                </Box>
              </Stack>

              <Box sx={{ minWidth: 0 }}>
                <Typography sx={{ fontSize: '.92rem', fontWeight: 800 }} noWrap>
                  {app.publisherName || 'Nicht zugeordnet'}
                </Typography>
                <Typography variant="caption" sx={{ color: app.ownerUid ? 'text.secondary' : 'warning.main', display: 'block', fontSize: '0.76rem' }} noWrap>
                  {app.ownerEmail || (app.ownerUid ? app.ownerUid : 'Kein Uploader zugeordnet')}
                </Typography>
              </Box>

              <Stack direction="row" spacing={1.1} flexWrap="wrap" useFlexGap alignItems="center">
                <Box
                  sx={(theme) => ({
                    px: 0.9,
                    py: 0.35,
                    borderRadius: '8px',
                    color: theme.palette.mode === 'dark' ? '#FFDBD1' : '#9A4E3F',
                    backgroundColor: theme.palette.mode === 'dark' ? 'rgba(255,180,164,.10)' : 'rgba(154,78,63,.08)',
                    fontSize: '.78rem',
                    fontWeight: 850,
                    lineHeight: 1.25,
                  })}
                >
                  {normalizeCategory(app.category)}
                </Box>
                <Box sx={{ display: 'flex', alignItems: 'baseline', gap: 0.5 }}>
                  <Typography sx={{ color: 'text.secondary', fontSize: '.72rem', fontWeight: 800 }}>Version</Typography>
                  <Typography sx={{ color: 'text.primary', fontSize: '.86rem', fontWeight: 850 }}>{app.version || 'k.A.'}</Typography>
                </Box>
                <Box sx={{ display: 'flex', alignItems: 'baseline', gap: 0.5 }}>
                  <Typography sx={{ color: 'text.secondary', fontSize: '.72rem', fontWeight: 800 }}>Build</Typography>
                  <Typography sx={{ color: 'text.primary', fontSize: '.86rem', fontWeight: 850 }}>v{app.versionCode || 0}</Typography>
                </Box>
              </Stack>

              <Box sx={{ display: 'flex', justifyContent: { xs: 'flex-start', lg: 'center' } }}>
                {canDeleteApp(app) && (
                  <IconButton
                    onClick={(event) => {
                      event.stopPropagation();
                      handleDeleteRequest(app);
                    }}
                    color="error"
                    title="App löschen"
                    size="small"
                    sx={{ border: '1px solid', borderColor: 'divider', borderRadius: '8px' }}
                  >
                    <DeleteIcon fontSize="small" />
                  </IconButton>
                )}
              </Box>
            </Box>
          ))
        )}
      </Paper>

      <Box
        sx={{
          mt: 1.5,
          display: 'flex',
          justifyContent: 'flex-end',
          gap: 1,
        }}
      >
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} alignItems={{ xs: 'stretch', sm: 'center' }}>
          {cleanupButton(true)}
          {iconReviewButton(true)}
        </Stack>
      </Box>

      <Dialog
        open={open}
        onClose={handleClose}
        maxWidth="lg"
        fullWidth
        scroll="paper"
        disableEscapeKeyDown={isUploading || saving}
        PaperProps={{
          sx: {
            maxWidth: 1180,
            backgroundColor: 'background.paper',
          }
        }}
      >
        <DialogTitle sx={{ px: { xs: 2.5, md: 3.5 }, pt: 3, pb: 2, fontWeight: 900 }}>
          {editId ? 'Store-Eintrag bearbeiten' : 'Neue App hinzufügen'}
        </DialogTitle>
        <DialogContent dividers sx={{ p: { xs: 2.5, md: 3.5 }, backgroundColor: 'background.default' }}>
          {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}

          {Object.keys(uploadTasks).length > 0 && (
            <Paper
              variant="outlined"
              sx={{
                position: 'sticky',
                top: 0,
                zIndex: 2,
                mb: 2.5,
                p: 2,
                borderRadius: 2,
                bgcolor: 'background.paper',
                boxShadow: 'none',
              }}
            >
              <Stack spacing={1.5}>
                {Object.entries(uploadTasks).map(([key, task]) => (
                  <Box key={key}>
                    <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 0.5 }}>
                      <Typography variant="caption" sx={{ fontWeight: 800 }}>
                        {task.label}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {task.detail} · {Math.round(task.progress)}%
                      </Typography>
                    </Stack>
                    <LinearProgress variant="determinate" value={Math.max(0, Math.min(100, task.progress))} />
                  </Box>
                ))}
              </Stack>
            </Paper>
          )}

          <Grid container spacing={2} alignItems="flex-start">
            <Grid item xs={12} md={5}>
              <Stack spacing={1.25}>
                <TextField
                  variant="filled"
                  InputLabelProps={{ shrink: true }}
                  sx={dialogFieldSx}
                  size="small"
                  label="Name der Anwendung" fullWidth required
                  value={formData.appName} onChange={(e) => setFormData({...formData, appName: e.target.value})}
                  helperText={apkMetadata ? 'Aus der APK vorgeschlagen, kann bewusst angepasst werden.' : ''}
                />
                <TextField
                  variant="filled"
                  InputLabelProps={{ shrink: true }}
                  sx={dialogFieldSx}
                  size="small"
                  label="Package Name (z.B. de.solvex.app)" fullWidth required
                  value={formData.packageName} onChange={(e) => setFormData({...formData, packageName: e.target.value})}
                  helperText={apkMetadata ? 'Aus der APK erkannt, kann bei Bedarf angepasst werden.' : ''}
                />
                <Stack direction="row" spacing={1.25}>
                  <TextField
                    variant="filled"
                    InputLabelProps={{ shrink: true }}
                    sx={dialogFieldSx}
                    size="small"
                    label="Publisher-ID" fullWidth
                    value={formData.publisherId}
                    onChange={(e) => setFormData({...formData, publisherId: e.target.value})}
                    placeholder="Solvex oder YvesProductivity"
                  />
                  <TextField
                    variant="filled"
                    InputLabelProps={{ shrink: true }}
                    sx={dialogFieldSx}
                    size="small"
                    label="Publisher-Name" fullWidth
                    value={formData.publisherName}
                    onChange={(e) => setFormData({...formData, publisherName: e.target.value})}
                    placeholder="z.B. SolveX oder Max Apps"
                  />
                </Stack>
                <Box>
                  {apkMetadata && (
                    <Alert severity="success" sx={{ borderRadius: '8px' }}>
                    APK-Daten übernommen. Alle Vorschläge bleiben editierbar.
                  </Alert>
                )}

                <Grid container spacing={1.5} alignItems="stretch">
                  <Grid item xs={12} sm={6}>
                    <Paper variant="outlined" sx={{ p: 1.5, height: '100%', borderRadius: 2, backgroundColor: 'background.paper' }}>
                      <Stack direction="row" spacing={1.5} alignItems="center">
                        {formData.iconUrl ? (
                          <img src={formData.iconUrl} alt="icon" style={{ ...appIconPreviewStyle, width: 64, height: 64, borderRadius: 8 }} />
                        ) : (
                          <Box sx={{ width: 64, height: 64, borderRadius: '8px', border: '1px dashed', borderColor: 'divider', flexShrink: 0 }} />
                        )}
                        <Box sx={{ minWidth: 0 }}>
                          <Typography variant="subtitle2">App Icon</Typography>
                          <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mb: 1 }}>
                            Kommt aus der APK. Ersetzen nur im Ausnahmefall.
                          </Typography>
                          <Button
                            variant="outlined"
                            component="label"
                            size="small"
                            disabled={!!uploadTasks.icon}
                          >
                            Icon ersetzen
                            <input type="file" hidden accept="image/jpeg,image/png,image/webp" onChange={(e) => handleFileUpload(e, 'icon')} />
                          </Button>
                        </Box>
                      </Stack>
                    </Paper>
                  </Grid>

                  <Grid item xs={12} sm={6}>
                    <Paper variant="outlined" sx={{ p: 1.5, height: '100%', borderRadius: 2, bgcolor: editId && !canEditApp(formData) ? 'action.disabledBackground' : 'background.paper', opacity: editId && !canEditApp(formData) ? 0.7 : 1 }}>
                      <Stack spacing={1}>
                        <Typography variant="subtitle2">APK Datei {(editId && !canEditApp(formData)) && '(Nur Admins)'}</Typography>
                        <Button
                          variant={formData.apkUrl ? "outlined" : "contained"}
                          component="label"
                          startIcon={<AndroidIcon />}
                          color="secondary"
                          size="small"
                          disabled={!!uploadTasks.apk || (editId && !canEditApp(formData))}
                          sx={{ alignSelf: 'flex-start' }}
                        >
                          {isReadingApk ? 'APK wird gelesen...' : formData.apkUrl ? 'APK ersetzen' : 'APK auswählen'}
                          <input type="file" hidden accept=".apk" onChange={(e) => handleFileUpload(e, 'apk')} />
                        </Button>
                        {formData.apkUrl && (
                          <Typography variant="caption" color="success.main" sx={{ display: 'block', wordBreak: 'break-word', lineHeight: 1.35 }}>
                            {getApkDisplayName(formData.apkFileName, formData.apkUrl, formData.version, formData.versionCode)}
                          </Typography>
                        )}
                      </Stack>
                    </Paper>
                  </Grid>

                  <Grid item xs={12}>
                    <Paper variant="outlined" sx={{
                      p: 1.5,
                      borderRadius: 2,
                      height: '100%',
                      bgcolor: formData.wearApkUrl ? 'rgba(63, 111, 104, 0.08)' : 'background.paper',
                      opacity: editId && !canEditApp(formData) ? 0.7 : 1
                    }}>
                      <Stack spacing={1}>
                        <Stack
                          direction={{ xs: 'column', sm: 'row' }}
                          spacing={1}
                          alignItems={{ xs: 'stretch', sm: 'center' }}
                        >
                          <FormControlLabel
                            control={
                              <Switch
                                checked={!!formData.wearApkUrl}
                                disabled={editId && !canEditApp(formData)}
                                onChange={(e) => {
                                  if (!e.target.checked) {
                                    setFormData({ ...formData, wearPackageName: '', wearApkUrl: '', wearApkFileName: '' });
                                  } else {
                                    setFormData({ ...formData, wearApkUrl: formData.wearApkUrl || 'pending' });
                                  }
                                }}
                              />
                            }
                            label={<Typography variant="subtitle2">Galaxy Watch Support {(editId && !canEditApp(formData)) && '(Nur Admins)'}</Typography>}
                            sx={{ m: 0, flex: '1 1 auto' }}
                          />

                          {formData.wearApkUrl && (
                            <Button
                              variant={formData.wearApkUrl && formData.wearApkUrl !== 'pending' ? "outlined" : "contained"}
                              component="label"
                              startIcon={<WatchIcon />}
                              color="info"
                              size="small"
                              disabled={!!uploadTasks.wearApk || (editId && !canEditApp(formData))}
                              sx={{ flex: { xs: '1 1 auto', sm: '0 0 auto' }, minWidth: { sm: 190 } }}
                            >
                              {formData.wearApkUrl && formData.wearApkUrl !== 'pending' ? 'Watch APK ersetzen' : 'Watch APK auswählen'}
                              <input type="file" hidden accept=".apk" onChange={(e) => handleFileUpload(e, 'wearApk')} />
                            </Button>
                          )}
                        </Stack>

                        {formData.wearApkUrl && formData.wearApkUrl !== 'pending' && (
                          <Typography variant="caption" color="success.main" sx={{ display: 'block', wordBreak: 'break-word', lineHeight: 1.35 }}>
                            {getApkDisplayName(formData.wearApkFileName, formData.wearApkUrl, formData.wearVersion, formData.wearVersionCode)}
                          </Typography>
                        )}
                      </Stack>
                    </Paper>
                  </Grid>

                  <Grid item xs={12}>
                    <Paper variant="outlined" sx={{ p: 1.5, height: '100%', borderRadius: 2, backgroundColor: 'background.paper' }}>
                      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} justifyContent="space-between" alignItems={{ xs: 'stretch', sm: 'center' }} sx={{ mb: 1.5 }}>
                        <Box>
                          <Typography variant="subtitle2">Screenshots</Typography>
                          <Typography variant="caption" sx={{ display: 'block', color: 'text.secondary' }}>
                            Bilder für die Detailansicht der App.
                          </Typography>
                        </Box>
                        <Button
                          component="label"
                          variant="outlined"
                          size="small"
                          startIcon={<AddIcon />}
                          disabled={!!uploadTasks.screenshot}
                          sx={{ alignSelf: { xs: 'stretch', sm: 'center' } }}
                        >
                          Datei auswählen
                          <input type="file" hidden multiple accept="image/jpeg,image/png,image/webp" onChange={(e) => handleFileUpload(e, 'screenshot')} />
                        </Button>
                      </Stack>
                    <Stack direction="row" spacing={1.25} sx={{ overflowX: 'auto', pb: 0.5 }}>
                      {formData.screenshots.map((url, index) => (
                        <Box
                          key={url}
                          draggable
                          onDragStart={() => setDraggedScreenshotIndex(index)}
                          onDragOver={(event) => event.preventDefault()}
                          onDrop={() => handleScreenshotDrop(index)}
                          sx={{
                            position: 'relative',
                            minWidth: 70,
                            height: 110,
                            borderRadius: '8px',
                            outline: draggedScreenshotIndex === index ? '2px solid' : '1px solid transparent',
                            outlineColor: 'primary.main',
                          }}
                        >
                          <img src={url} alt="screen" style={{ width: '100%', height: '100%', objectFit: 'cover', borderRadius: 8 }} />
                          <IconButton
                            size="small"
                            title="Ziehen zum Sortieren"
                            sx={{ position: 'absolute', top: 4, left: 4, bgcolor: 'rgba(0,0,0,0.42)', color: 'white', cursor: 'grab' }}
                          >
                            <DragIcon fontSize="small" />
                          </IconButton>
                          <IconButton
                            size="small"
                            onClick={() => removeScreenshot(url)}
                            sx={{ position: 'absolute', top: 4, right: 4, bgcolor: 'rgba(0,0,0,0.5)', color: 'white', '&:hover': { bgcolor: 'error.main' } }}
                          >
                            <DeleteIcon fontSize="small" />
                          </IconButton>
                          <Stack
                            direction="row"
                            spacing={0.5}
                            sx={{ position: 'absolute', left: 4, right: 4, bottom: 4, justifyContent: 'space-between' }}
                          >
                            <IconButton
                              size="small"
                              disabled={index === 0}
                              onClick={() => moveScreenshot(index, index - 1)}
                              sx={{ bgcolor: 'rgba(0,0,0,0.46)', color: 'white', '&.Mui-disabled': { color: 'rgba(255,255,255,.34)' } }}
                            >
                              <MoveLeftIcon sx={{ fontSize: 14 }} />
                            </IconButton>
                            <IconButton
                              size="small"
                              disabled={index === formData.screenshots.length - 1}
                              onClick={() => moveScreenshot(index, index + 1)}
                              sx={{ bgcolor: 'rgba(0,0,0,0.46)', color: 'white', '&.Mui-disabled': { color: 'rgba(255,255,255,.34)' } }}
                            >
                              <MoveRightIcon sx={{ fontSize: 14 }} />
                            </IconButton>
                          </Stack>
                        </Box>
                      ))}
                      {screenshotQueue.map((item) => (
                        <Box key={item.id} sx={{ position: 'relative', minWidth: 70, height: 110, opacity: 0.82 }}>
                          <img src={item.previewUrl} alt={item.name} style={{ width: '100%', height: '100%', objectFit: 'cover', borderRadius: 8, filter: 'saturate(.8)' }} />
                          <Box sx={{ position: 'absolute', inset: 0, display: 'flex', flexDirection: 'column', justifyContent: 'flex-end', p: 1, borderRadius: '8px', backgroundColor: 'rgba(32,33,36,.54)' }}>
                            <Typography variant="caption" sx={{ color: 'white', lineHeight: 1.1 }}>{item.status}</Typography>
                            <LinearProgress variant="determinate" value={item.progress} sx={{ mt: 0.75, height: 4, borderRadius: 10 }} />
                          </Box>
                        </Box>
                      ))}
                      {formData.screenshots.length === 0 && screenshotQueue.length === 0 && (
                        <Box
                          sx={{
                            minWidth: 70,
                            height: 110,
                            border: '1px dashed',
                            borderColor: 'divider',
                            borderRadius: '8px',
                            display: 'flex',
                            alignItems: 'center',
                            justifyContent: 'center',
                            color: 'text.secondary',
                            backgroundColor: 'background.default',
                          }}
                        >
                          <AddIcon />
                        </Box>
                      )}
                    </Stack>
                    <Typography variant="caption" sx={{ display: 'block', mt: 1, color: 'text.secondary' }}>
                      JPG, PNG oder WEBP. Mehrere Bilder können gleichzeitig ausgewählt und danach sortiert werden.
                    </Typography>
                    </Paper>
                  </Grid>
                </Grid>
                </Box>
              </Stack>
            </Grid>

            <Grid item xs={12} md={7}>
              <Stack spacing={1.25}>
                <Stack direction="row" spacing={1.25}>
                  <TextField
                    variant="filled"
                    InputLabelProps={{ shrink: true }}
                    sx={dialogFieldSx}
                    size="small"
                    label="Kategorie" select fullWidth
                    value={formData.category} onChange={(e) => setFormData({...formData, category: e.target.value})}
                  >
                    {CATEGORIES.filter(c => c !== 'System' || formData.packageName === 'de.solvex.store').map(c => (
                      <MenuItem key={c} value={c}>{c}</MenuItem>
                    ))}
                  </TextField>
                  <TextField
                    variant="filled"
                    InputLabelProps={{ shrink: true }}
                    sx={dialogFieldSx}
                    size="small"
                    label="Release Kanal" select fullWidth
                    value={formData.releaseChannel} onChange={(e) => setFormData({...formData, releaseChannel: e.target.value})}
                  >
                    {CHANNELS.map(c => <MenuItem key={c} value={c}>{c}</MenuItem>)}
                  </TextField>
                </Stack>
                {isAdmin && (
                  <TextField
                    variant="filled"
                    InputLabelProps={{ shrink: true }}
                    sx={dialogFieldSx}
                    size="small"
                    label="Bereich" select fullWidth
                    value={formData.areaId} onChange={(e) => setFormData({...formData, areaId: e.target.value})}
                    helperText={
                      formData.areaId
                        ? 'Nur freigeschaltete Konten sehen diesen Eintrag. Neu hochgeladene Dateien landen im geschützten Ordner.'
                        : 'Für alle Konten sichtbar.'
                    }
                  >
                    <MenuItem value={PUBLIC_AREA_ID}>Für alle sichtbar</MenuItem>
                    {appAreas.map(area => (
                      <MenuItem key={area.id} value={area.id}>{area.name}</MenuItem>
                    ))}
                  </TextField>
                )}
                <TextField
                  variant="filled"
                  InputLabelProps={{ shrink: true }}
                  sx={dialogFieldSx}
                  label="Beschreibung" multiline rows={10} fullWidth
                  value={formData.description} onChange={(e) => setFormData({...formData, description: e.target.value})}
                  helperText={apkMetadata
                    ? (apkMetadata.description
                      ? 'Aus assets/store-description.txt der APK übernommen.'
                      : 'Keine Beschreibung in der APK. Sie kommt aus assets/store-description.txt.')
                    : ''}
                />
                <TextField
                  variant="filled"
                  InputLabelProps={{ shrink: true }}
                  sx={dialogFieldSx}
                  label="Changelog / Was ist neu?" multiline rows={9} fullWidth
                  value={formData.changelog} onChange={(e) => setFormData({...formData, changelog: e.target.value})}
                />
              </Stack>
            </Grid>
          </Grid>
        </DialogContent>
        <DialogActions sx={{ px: { xs: 2.5, md: 3.5 }, py: 2.25, borderTop: '1px solid', borderColor: 'divider', backgroundColor: 'background.paper' }}>
          <Button onClick={handleClose} disabled={isUploading}>Abbrechen</Button>
          <Button
            onClick={handleSubmit}
            variant="contained"
            disabled={saving || isUploading || !formData.appName || !formData.packageName}
            size="large"
          >
            {saving ? 'Speichere...' : editId ? 'Änderungen speichern' : 'App veröffentlichen'}
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={iconReviewOpen} onClose={handleCloseIconReview} maxWidth="lg" fullWidth disableEscapeKeyDown={normalizingIcons || generatingIconReview}>
        <DialogTitle sx={{ fontWeight: 'bold' }}>
          Icons prüfen & normalisieren
        </DialogTitle>
        <DialogContent dividers sx={{ minHeight: 400 }}>
          <Stack spacing={2}>
            {generatingIconReview && iconReviewItems.length === 0 ? (
              <Box sx={{ display: 'flex', flexDirection: 'column', alignItems: 'center', py: 10, textAlign: 'center' }}>
                <CircularProgress size={64} thickness={4} sx={{ mb: 3 }} />
                <Typography variant="h6" gutterBottom>Icons werden analysiert...</Typography>
                <Typography variant="body2" color="text.secondary" sx={{ maxWidth: 450 }}>
                  Wir bereiten die Vorschauen für {iconReviewSelectedIds.length} Apps vor.
                  Dies kann je nach Verbindung und Anzahl der Icons einen Moment dauern.
                </Typography>
                {Object.entries(uploadTasks).filter(([k]) => k === 'normalizeIcons').map(([k, task]) => (
                  <Box key={k} sx={{ width: '100%', maxWidth: 300, mt: 3 }}>
                    <LinearProgress variant="determinate" value={task.progress} sx={{ height: 8, borderRadius: 4 }} />
                    <Typography variant="caption" sx={{ mt: 1, display: 'block' }}>{task.detail}</Typography>
                  </Box>
                ))}
              </Box>
            ) : iconReviewItems.length === 0 ? (
              <Grid container spacing={1.5}>
                {editableAppsWithIcons.map((app) => (
                  <Grid item xs={12} sm={6} md={4} key={app.id}>
                    <Paper
                      variant="outlined"
                      sx={{
                        p: 1.5,
                        borderRadius: '8px',
                        borderColor: iconReviewSelectedIds.includes(app.id) ? 'primary.main' : 'divider',
                      }}
                    >
                      <FormControlLabel
                        sx={{ alignItems: 'center', m: 0, width: '100%' }}
                        control={
                          <Checkbox
                            checked={iconReviewSelectedIds.includes(app.id)}
                            onChange={() => toggleIconReviewSelection(app.id)}
                            disabled={generatingIconReview}
                          />
                        }
                        label={
                          <Stack direction="row" spacing={1.25} alignItems="center" sx={{ minWidth: 0 }}>
                            <img src={app.iconUrl} alt={`${app.appName} Icon`} style={{ width: 44, height: 44, borderRadius: 8, objectFit: 'cover', flexShrink: 0 }} />
                            <Box sx={{ minWidth: 0 }}>
                              <Typography variant="subtitle2" noWrap>{app.appName || app.packageName}</Typography>
                              <Typography variant="caption" color="text.secondary" noWrap sx={{ display: 'block' }}>
                                {app.packageName}
                              </Typography>
                            </Box>
                          </Stack>
                        }
                      />
                    </Paper>
                  </Grid>
                ))}
              </Grid>
            ) : (
              <Grid container spacing={1.5}>
                {iconReviewItems.map((item) => (
                  <Grid item xs={12} sm={6} md={4} key={item.app.id}>
                    <Paper
                      variant="outlined"
                      sx={{
                        p: 1.5,
                        borderRadius: '8px',
                        borderColor: item.selected ? 'primary.main' : 'divider',
                      }}
                    >
                      <Stack spacing={1.25}>
                        <Stack direction="row" justifyContent="space-between" spacing={1} alignItems="center">
                          <Box sx={{ minWidth: 0 }}>
                            <Typography variant="subtitle2" noWrap>{item.app.appName || item.app.packageName}</Typography>
                            <Typography variant="caption" color="text.secondary" noWrap sx={{ display: 'block' }}>
                              {item.app.packageName}
                            </Typography>
                          </Box>
                          <Checkbox
                            checked={!!item.selected}
                            onChange={() => toggleIconReviewItem(item.app.id)}
                            disabled={!item.iconFile || normalizingIcons}
                          />
                        </Stack>

                        {item.error ? (
                          <Alert severity="warning" sx={{ borderRadius: '8px' }}>{item.error}</Alert>
                        ) : (
                          <Stack direction="row" spacing={1.5} alignItems="center">
                            <Box>
                              <Typography variant="caption" color="text.secondary">Aktuell</Typography>
                              <img src={item.app.iconUrl} alt="Aktuelles Icon" style={{ width: 72, height: 72, borderRadius: 8, objectFit: 'cover', marginTop: 4 }} />
                            </Box>
                            <Box>
                              <Typography variant="caption" color="text.secondary">Neu</Typography>
                              <img src={item.previewUrl} alt="Normalisiertes Icon" style={{ width: 72, height: 72, borderRadius: 8, objectFit: 'cover', marginTop: 4 }} />
                            </Box>
                          </Stack>
                        )}
                      </Stack>
                    </Paper>
                  </Grid>
                ))}
                {generatingIconReview && (
                  <Grid item xs={12} sm={6} md={4}>
                    <Paper
                      variant="outlined"
                      sx={{
                        p: 1.5,
                        borderRadius: '8px',
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                        height: '100%',
                        minHeight: 140,
                        borderStyle: 'dashed',
                        backgroundColor: 'action.hover'
                      }}
                    >
                      <CircularProgress size={24} sx={{ mb: 1.5 }} />
                      <Typography variant="caption" color="text.secondary">Lade weitere...</Typography>
                    </Paper>
                  </Grid>
                )}
              </Grid>
            )}
          </Stack>
        </DialogContent>
        <DialogActions sx={{ p: 2.5 }}>
          <Button onClick={handleCloseIconReview} disabled={normalizingIcons || generatingIconReview}>Abbrechen</Button>
          {iconReviewItems.length === 0 ? (
            <Button
              onClick={generateIconReview}
              variant="contained"
              disabled={generatingIconReview || iconReviewSelectedIds.length === 0}
            >
              {generatingIconReview ? 'Vorschau wird gerendert...' : 'Vorschau rendern'}
            </Button>
          ) : (
            <Button
              onClick={normalizeExistingIcons}
              variant="contained"
              disabled={normalizingIcons || iconReviewItems.filter((item) => item.selected && item.iconFile).length === 0}
            >
              {normalizingIcons ? 'Übernehme...' : 'Ausgewählte übernehmen'}
            </Button>
          )}
        </DialogActions>
      </Dialog>

      <Dialog open={!!replaceTarget} onClose={handleReplaceClose} maxWidth="sm" fullWidth disableEscapeKeyDown={saving}>
        <DialogTitle sx={{ fontWeight: 'bold' }}>Bestehende App ersetzen?</DialogTitle>
        <DialogContent>
          <Alert severity="info" sx={{ mb: 2 }}>
            Eine App mit diesem Package-Namen ist bereits online. Die neue Version kann den bestehenden Eintrag automatisch ersetzen.
          </Alert>
          <Stack spacing={1.5}>
            <Typography variant="body1">
              Bestehend: <strong>{replaceTarget?.appName}</strong> v{replaceTarget?.version} ({replaceTarget?.packageName})
            </Typography>
            <Typography variant="body1">
              Neu: <strong>{pendingSaveData?.appName}</strong> v{pendingSaveData?.version} ({pendingSaveData?.packageName})
            </Typography>
            <Typography variant="body2" sx={{ color: 'text.secondary' }}>
              Nach erfolgreicher Übernahme werden ersetzte APKs und nicht mehr verwendete Medien automatisch aus dem Storage gelöscht. Eine vorhandene Handy- oder Watch-Datei bleibt erhalten, solange sie nicht ersetzt wird.
            </Typography>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ p: 3 }}>
          <Button onClick={handleReplaceClose} disabled={saving}>Abbrechen</Button>
          <Button onClick={handleReplaceConfirm} disabled={saving} variant="contained">
            {saving ? 'Ersetze...' : 'Alte Version ersetzen'}
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={!!deleteTarget} onClose={handleDeleteClose} maxWidth="xs" fullWidth disableEscapeKeyDown={deleting}>
        <DialogTitle sx={{ fontWeight: 'bold' }}>App löschen</DialogTitle>
        <DialogContent>
          <Alert severity="warning" sx={{ mb: 2 }}>
            Diese Aktion entfernt den App-Eintrag aus Firestore und löscht die zugehörigen APK-, Icon- und Screenshot-Dateien aus Firebase Storage.
          </Alert>
          <Typography variant="body1" sx={{ mb: 2 }}>
            Möchtest du {deleteTarget?.appName ? `"${deleteTarget.appName}"` : 'diese App'} wirklich löschen?
          </Typography>
          <TextField
            fullWidth
            label="App-Namen zur Bestätigung eingeben"
            value={deleteConfirmText}
            onChange={(event) => setDeleteConfirmText(event.target.value)}
            disabled={deleting}
            helperText={deleteTarget?.appName ? `Erforderlich: ${deleteTarget.appName}` : ''}
          />
        </DialogContent>
        <DialogActions sx={{ p: 3 }}>
          <Button onClick={handleDeleteClose} disabled={deleting}>Abbrechen</Button>
          <Button
            onClick={handleDeleteConfirm}
            color="error"
            variant="contained"
            disabled={deleting || !deleteTarget || deleteConfirmText !== deleteTarget.appName || !canDeleteApp(deleteTarget)}
          >
            {deleting ? 'Lösche...' : 'Endgültig löschen'}
          </Button>
        </DialogActions>
      </Dialog>

      <Snackbar
        open={!!success}
        autoHideDuration={4000}
        onClose={() => setSuccess(null)}
        message={success}
      />
    </Box>
  );
};

export default Apps;
