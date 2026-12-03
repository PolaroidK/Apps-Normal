import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Alert, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogContentText,
  DialogTitle, IconButton, MenuItem, Paper, Snackbar, Stack, TextField, Tooltip, Typography } from '@mui/material';
import { AddRounded as AddIcon, DeleteOutlineRounded as DeleteIcon, DownloadRounded as DownloadIcon,
  EditRounded as EditIcon, DesktopWindowsRounded as WindowsIcon } from '@mui/icons-material';
import { deleteWindowsApp, downloadWindowsApp, saveWindowsApp, subscribeToWindowsApps,
  subscribeToWindowsAreas, uploadWindowsFile } from '../services/firebaseService';
import { useAuth } from '../context/AuthContext';
import WindowsUploadDialog from './windows/WindowsUploadDialog';
import { formatBytes, formatUploadDate, sortByNewest } from './windows/windowsArchive';
import PageHeader from '../components/PageHeader';

const WindowsApps = () => {
  const { isAdmin, windowsAreas, currentUser } = useAuth();
  const [entries, setEntries] = useState([]);
  const [areas, setAreas] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('');
  const [areaFilter, setAreaFilter] = useState('');
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editEntry, setEditEntry] = useState(null);
  const [uploading, setUploading] = useState(false);
  const [progress, setProgress] = useState(0);
  const [uploadError, setUploadError] = useState(null);
  const pendingUpload = useRef(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [downloading, setDownloading] = useState(null);
  const [notice, setNotice] = useState(null);
  const accessKey = JSON.stringify(windowsAreas);

  useEffect(() => {
    setEntries([]); setLoading(true); setLoadError(null);
    return subscribeToWindowsApps(next => { setEntries(next); setLoading(false); },
      error => { setEntries([]); setLoadError(error.message || 'Der Katalog konnte nicht geladen werden.'); setLoading(false); },
      { isAdmin, windowsAreas: JSON.parse(accessKey) });
  }, [isAdmin, accessKey, currentUser?.uid]);

  useEffect(() => {
    setAreas([]);
    if (!isAdmin) return undefined;
    return subscribeToWindowsAreas(setAreas, error => setLoadError('Windows-Bereiche konnten nicht geladen werden: ' + error.message));
  }, [isAdmin]);

  const categories = [...new Set(entries.map(entry => entry.category).filter(Boolean))].sort((a, b) => a.localeCompare(b, 'de'));
  const visibleAreas = isAdmin ? areas : [...new Map(entries.filter(entry => entry.areaId)
    .map(entry => [entry.areaId, { id: entry.areaId, name: entry.areaName || 'Windows-Bereich' }])).values()];
  const selectedCategory = categories.includes(category) ? category : '';
  const selectedArea = visibleAreas.some(area => area.id === areaFilter) ? areaFilter : '';
  const sorted = useMemo(() => sortByNewest(entries).filter(entry =>
    (!selectedCategory || entry.category === selectedCategory) && (!selectedArea || entry.areaId === selectedArea)
    && `${entry.name} ${entry.description || ''} ${entry.version || ''}`.toLocaleLowerCase('de').includes(search.trim().toLocaleLowerCase('de'))),
  [entries, search, selectedCategory, selectedArea]);

  const openDialog = (entry = null) => {
    pendingUpload.current = null;
    setEditEntry(entry); setUploadError(null); setProgress(0); setDialogOpen(true);
  };

  const handleSubmit = async (file, form) => {
    if (!isAdmin || uploading) return;
    setUploading(true); setUploadError(null);
    try {
      let archivePath;
      if (file) {
        if (pendingUpload.current?.file !== file) {
          const path = await uploadWindowsFile(file, setProgress);
          pendingUpload.current = { file, path };
        }
        archivePath = pendingUpload.current.path;
      }
      const result = await saveWindowsApp({ name: form.name.trim(), version: form.version.trim(),
        description: form.description.trim(), category: form.category, areaId: form.areaId,
        ...(archivePath ? { archivePath } : {}) }, editEntry?.id);
      setDialogOpen(false); setEditEntry(null); pendingUpload.current = null;
      setNotice({ severity: result.cleanupPending ? 'warning' : 'success', message: result.cleanupPending
        ? 'Die Anwendung wurde gespeichert. Die alte Datei ist gesperrt, ihre Bereinigung steht noch aus.'
        : `„${form.name.trim()}“ wurde gespeichert.` });
    } catch (error) {
      setUploadError(error.message || 'Speichern fehlgeschlagen. Bitte erneut versuchen.');
    } finally { setUploading(false); }
  };

  const handleDelete = async () => {
    if (!isAdmin || !deleteTarget) return;
    setDeleting(true);
    try {
      const result = await deleteWindowsApp(deleteTarget);
      setNotice({ severity: result.cleanupPending ? 'warning' : 'success', message: result.cleanupPending
        ? 'Der Eintrag wurde gelöscht. Die gesperrte Datei muss noch bereinigt werden.' : 'Die Anwendung wurde gelöscht.' });
      setDeleteTarget(null);
    } catch (error) { setNotice({ severity: 'error', message: error.message || 'Löschen fehlgeschlagen.' }); }
    finally { setDeleting(false); }
  };

  const handleDownload = async entry => {
    setDownloading(entry.id);
    try {
      const blob = await downloadWindowsApp(entry);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url; link.download = entry.fileName || `${entry.name}.zip`;
      document.body.appendChild(link); link.click(); link.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch { setNotice({ severity: 'error', message: 'Der Download ist fehlgeschlagen. Prüfe Verbindung und Bereichsfreigabe und versuche es erneut.' }); }
    finally { setDownloading(null); }
  };

  return (
    <Box>
      <PageHeader title="Windows-Apps" description="Windows-Anwendungen aus deinen freigeschalteten Bereichen – mit Kategorie und aktuellem Versionsstand." icon={<WindowsIcon />} />
      {loadError && <Alert severity="error" sx={{ mb: 2 }}>{loadError}</Alert>}
      {isAdmin && !areas.length && !loadError && <Alert severity="info" sx={{ mb: 2 }}>
        Lege zuerst unter Windows-Bereiche einen Bereich mit freigeschalteten Konten an. Danach kannst du ihn beim Upload unter „Sichtbar für“ auswählen.
      </Alert>}
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
        <TextField label="Windows-Anwendungen suchen" value={search} onChange={event => setSearch(event.target.value)} size="small" fullWidth />
        <TextField select label="Kategorie filtern" value={selectedCategory} onChange={event => setCategory(event.target.value)} size="small" sx={{ minWidth: 210 }}>
          <MenuItem value="">Alle Kategorien</MenuItem>
          {categories.map(value => <MenuItem key={value} value={value}>{value}</MenuItem>)}
        </TextField>
        <TextField select label="Bereich filtern" value={selectedArea} onChange={event => setAreaFilter(event.target.value)} size="small" sx={{ minWidth: 210 }}>
          <MenuItem value="">Alle freigeschalteten Bereiche</MenuItem>
          {visibleAreas.map(area => <MenuItem key={area.id} value={area.id}>{area.name}</MenuItem>)}
        </TextField>
      </Stack>
      <Paper elevation={0} sx={{ borderRadius: 2, overflow: 'hidden' }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} alignItems={{ xs: 'flex-start', sm: 'center' }}
          justifyContent="space-between" sx={{ px: 2, py: 1.5, borderBottom: '1px solid', borderColor: 'divider' }}>
          <Typography sx={{ fontWeight: 800 }}>{loading ? 'Wird geladen …' : `${sorted.length} ${sorted.length === 1 ? 'Anwendung' : 'Anwendungen'}`}</Typography>
          {isAdmin && <Button variant="contained" size="small" startIcon={<AddIcon />} onClick={() => openDialog()} disabled={!areas.length || Boolean(loadError)}>
            Anwendung hochladen
          </Button>}
        </Stack>
        {!loading && !loadError && !sorted.length && <Box sx={{ px: 2, py: 5, textAlign: 'center' }}>
          <Typography sx={{ fontWeight: 800, mb: 0.5 }}>Keine Anwendungen verfügbar</Typography>
          <Typography variant="body2" color="text.secondary">
            {!isAdmin && !windowsAreas.length ? 'Du bist noch für keinen Windows-Bereich freigeschaltet. Wende dich an die Administration.'
              : entries.length ? 'Für diese Suche oder Filter gibt es keine Treffer.' : 'In den ausgewählten Bereichen sind noch keine Anwendungen hinterlegt.'}
          </Typography>
        </Box>}
        {sorted.map(entry => <Stack key={entry.id} data-testid="windows-entry" direction={{ xs: 'column', sm: 'row' }} spacing={2}
          justifyContent="space-between" alignItems={{ xs: 'flex-start', sm: 'center' }}
          sx={{ p: 2, borderBottom: '1px solid', borderColor: 'divider', '&:last-of-type': { borderBottom: 'none' } }}>
          <Box sx={{ minWidth: 0, overflowWrap: 'anywhere' }}>
            <Typography variant="h6" sx={{ fontSize: '1.05rem', fontWeight: 850 }}>{entry.name}</Typography>
            <Stack direction="row" spacing={1} useFlexGap flexWrap="wrap" sx={{ my: 0.75 }}>
              <Chip size="small" label={entry.version ? `Version ${entry.version}` : 'Version fehlt'} />
              <Chip size="small" variant="outlined" label={entry.category || 'Nicht kategorisiert'} />
              <Chip size="small" color={entry.areaId ? 'primary' : 'warning'} variant="outlined"
                label={entry.areaName || (entry.areaId ? 'Windows-Bereich' : 'Noch keinem Bereich zugeordnet')} />
              {isAdmin && !entry.catalogReady && <Chip size="small" color="warning" label="Nur für Administratoren" />}
            </Stack>
            {entry.description && <Typography variant="body2" color="text.secondary">{entry.description}</Typography>}
            <Typography variant="caption" color="text.secondary" component="div" sx={{ mt: 0.5 }}>
              {entry.fileName} · {formatBytes(entry.sizeBytes)} · Stand {formatUploadDate(entry.updatedAt || entry.createdAt)}
            </Typography>
          </Box>
          <Stack direction="row" spacing={0.5} sx={{ flexShrink: 0 }}>
            <Button size="small" startIcon={<DownloadIcon />} onClick={() => handleDownload(entry)}
              disabled={downloading !== null || (!entry.archivePath && !entry.archiveUrl)}>
              {downloading === entry.id ? 'Wird geladen …' : 'Herunterladen'}
            </Button>
            {isAdmin && <>
              <Tooltip title="Bearbeiten oder neue Version"><IconButton aria-label={`Bearbeiten: ${entry.name}`} onClick={() => openDialog(entry)}><EditIcon /></IconButton></Tooltip>
              <Tooltip title="Löschen"><IconButton aria-label={`Löschen: ${entry.name}`} color="error" onClick={() => setDeleteTarget(entry)}><DeleteIcon /></IconButton></Tooltip>
            </>}
          </Stack>
        </Stack>)}
      </Paper>
      {isAdmin && <WindowsUploadDialog open={dialogOpen} entry={editEntry} areas={areas} onClose={() => { setDialogOpen(false); setEditEntry(null); }}
        onSubmit={handleSubmit} uploading={uploading} progress={progress} error={uploadError} />}
      <Dialog open={Boolean(deleteTarget) && isAdmin} onClose={() => !deleting && setDeleteTarget(null)}>
        <DialogTitle>Eintrag löschen?</DialogTitle>
        <DialogContent><DialogContentText>„{deleteTarget?.name}“ wird samt Datei entfernt. Das lässt sich nicht rückgängig machen.</DialogContentText></DialogContent>
        <DialogActions><Button onClick={() => setDeleteTarget(null)} disabled={deleting}>Abbrechen</Button>
          <Button color="error" variant="contained" onClick={handleDelete} disabled={deleting}>{deleting ? 'Wird gelöscht …' : 'Löschen'}</Button>
        </DialogActions>
      </Dialog>
      <Snackbar open={Boolean(notice)} autoHideDuration={6000} onClose={() => setNotice(null)}>
        <Alert severity={notice?.severity || 'info'} onClose={() => setNotice(null)}>{notice?.message}</Alert>
      </Snackbar>
    </Box>
  );
};

export default WindowsApps;
