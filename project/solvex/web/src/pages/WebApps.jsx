import React, { useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Avatar,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  IconButton,
  Paper,
  Snackbar,
  Stack,
  Tooltip,
  Typography,
} from '@mui/material';
import {
  AddRounded as AddIcon,
  AutorenewRounded as IconRefreshIcon,
  DeleteOutlineRounded as DeleteIcon,
  EditRounded as EditIcon,
  LanguageRounded as WebIcon,
  OpenInNewRounded as OpenIcon,
  RefreshRounded as RefreshIcon,
} from '@mui/icons-material';
import {
  checkWebAppStatuses,
  deleteWebApp,
  refreshWebAppIcons,
  saveWebApp,
  subscribeToWebApps,
} from '../services/firebaseService';
import { useAuth } from '../context/AuthContext';
import PageHeader from '../components/PageHeader';
import WebAppFormDialog from './webapps/WebAppFormDialog';

/**
 * Verzeichnis der Web-Anwendungen.
 *
 * Die Einträge lagen früher als Konstante in dieser Datei und ließen sich nur
 * per Codeänderung pflegen. Sie kommen jetzt aus der Collection `webApps`.
 * Alle Admins dürfen die Einträge pflegen; die Regeln setzen das serverseitig durch.
 */
const WebApps = () => {
  const { isAdmin } = useAuth();
  const [entries, setEntries] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);

  const [statuses, setStatuses] = useState({});
  const [checking, setChecking] = useState(false);
  const [refreshingIcons, setRefreshingIcons] = useState(false);

  const [formOpen, setFormOpen] = useState(false);
  const [editEntry, setEditEntry] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState(null);

  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [notice, setNotice] = useState(null);

  useEffect(() => {
    const unsubscribe = subscribeToWebApps(
      (next) => { setEntries(next); setLoading(false); },
      (error) => { setLoadError(error?.message || 'Das Verzeichnis konnte nicht geladen werden.'); setLoading(false); }
    );
    return unsubscribe;
  }, []);

  const sorted = useMemo(
    () => [...entries].sort((a, b) => (a.name || '').localeCompare(b.name || '', 'de')),
    [entries]
  );

  const refreshStatuses = async () => {
    if (sorted.length === 0) return;
    setChecking(true);
    try {
      const results = await checkWebAppStatuses(sorted.map((entry) => entry.url).filter(Boolean));
      setStatuses(results.reduce((map, result) => { map[result.url] = result; return map; }, {}));
    } catch {
      setStatuses({});
    } finally {
      setChecking(false);
    }
  };

  useEffect(() => {
    if (!loading && sorted.length > 0) refreshStatuses();
    // Absichtlich nur beim ersten geladenen Bestand, nicht bei jeder Änderung.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loading]);

  const handleRefreshIcons = async () => {
    setRefreshingIcons(true);
    try {
      const results = await refreshWebAppIcons();
      const updated = results.filter((result) => result.status === 'updated').length;
      setNotice(updated > 0
        ? `${updated} Icon${updated === 1 ? '' : 's'} aktualisiert.`
        : 'Alle Icons sind aktuell.');
    } catch (error) {
      setNotice(error?.message || 'Der Icon-Abgleich ist fehlgeschlagen.');
    } finally {
      setRefreshingIcons(false);
    }
  };

  const handleSubmit = async (data) => {
    setSaving(true);
    setSaveError(null);
    try {
      await saveWebApp(data, editEntry?.id || null);
      setFormOpen(false);
      setEditEntry(null);
      setNotice(editEntry ? 'Eintrag gespeichert.' : 'Web-App hinzugefügt. Das Icon wird im Hintergrund geholt.');
      if (!editEntry) {
        // Für neue Einträge sofort ein Icon besorgen, statt bis zum
        // nächtlichen Lauf zu warten.
        refreshWebAppIcons().catch(() => {});
      }
    } catch (error) {
      setSaveError(error?.message || 'Speichern fehlgeschlagen.');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    try {
      await deleteWebApp(deleteTarget.id);
      setNotice(`„${deleteTarget.name}" wurde entfernt.`);
      setDeleteTarget(null);
    } catch (error) {
      setNotice(error?.message || 'Löschen fehlgeschlagen.');
    } finally {
      setDeleting(false);
    }
  };

  return (
    <Box>
      <PageHeader
        title="Web-Apps"
        description="Schneller Zugriff auf freigegebene Solvex-Webanwendungen."
        icon={<WebIcon />}
      />

      {loadError && <Alert severity="error" sx={{ mb: 2 }}>{loadError}</Alert>}

      <Paper elevation={0} sx={{ borderRadius: 2, overflow: 'hidden' }}>
        <Stack
          direction={{ xs: 'column', md: 'row' }}
          spacing={{ xs: 1, md: 2 }}
          alignItems={{ xs: 'stretch', md: 'center' }}
          justifyContent="space-between"
          sx={{
            px: 2, py: 1.5,
            borderBottom: '1px solid', borderColor: 'divider',
            bgcolor: (theme) => theme.palette.primary.main + '06',
          }}
        >
          <Stack direction="row" spacing={1} alignItems="center">
            <WebIcon fontSize="small" color="primary" />
            <Typography sx={{ fontWeight: 900 }}>
              {loading ? 'Wird geladen …' : `${sorted.length} Web-Apps`}
            </Typography>
          </Stack>
          <Stack direction="row" spacing={1} flexWrap="wrap">
            <Button size="small" startIcon={<RefreshIcon />} onClick={refreshStatuses} disabled={checking || loading}
              sx={{ borderRadius: '8px', fontWeight: 850 }}>
              {checking ? 'Prüfe …' : 'Status prüfen'}
            </Button>
            <Button size="small" startIcon={<IconRefreshIcon />} onClick={handleRefreshIcons} disabled={refreshingIcons || loading}
              sx={{ borderRadius: '8px', fontWeight: 850 }}>
              {refreshingIcons ? 'Hole Icons …' : 'Icons abgleichen'}
            </Button>
            <Button size="small" variant="contained" startIcon={<AddIcon />}
              onClick={() => { setEditEntry(null); setSaveError(null); setFormOpen(true); }}
              sx={{ borderRadius: '8px', fontWeight: 850 }}>
              Hinzufügen
            </Button>
          </Stack>
        </Stack>

        {!loading && sorted.length === 0 && (
          <Box sx={{ px: 2, py: 5, textAlign: 'center' }}>
            <Typography sx={{ fontWeight: 800, mb: 0.5 }}>Noch keine Web-App eingetragen</Typography>
            <Typography variant="body2" color="text.secondary">
              Füge eine Adresse hinzu; Icon und Status werden automatisch ermittelt.
            </Typography>
          </Box>
        )}

        {sorted.map((entry) => {
          const status = statuses[entry.url];
          const mayEdit = isAdmin;
          return (
            <Stack
              key={entry.id}
              direction={{ xs: 'column', sm: 'row' }}
              spacing={{ xs: 1, sm: 2 }}
              alignItems={{ xs: 'flex-start', sm: 'center' }}
              justifyContent="space-between"
              sx={{
                px: 2, py: 1.5,
                borderBottom: '1px solid', borderColor: 'divider',
                '&:last-of-type': { borderBottom: 'none' },
              }}
            >
              <Stack direction="row" spacing={1.5} alignItems="center" sx={{ minWidth: 0 }}>
                <Avatar src={entry.iconUrl || undefined} variant="rounded" sx={{ width: 40, height: 40, fontWeight: 900 }}>
                  {entry.initials || '??'}
                </Avatar>
                <Box sx={{ minWidth: 0 }}>
                  <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap">
                    <Typography sx={{ fontWeight: 850 }} noWrap>{entry.name}</Typography>
                    {entry.category && <Chip size="small" label={entry.category} sx={{ fontWeight: 800 }} />}
                    {status && (
                      <Chip
                        size="small"
                        color={status.online ? 'success' : 'error'}
                        label={status.online ? 'Online' : 'Offline'}
                        sx={{ fontWeight: 800 }}
                      />
                    )}
                  </Stack>
                  {entry.description && (
                    <Typography variant="body2" color="text.secondary" noWrap>{entry.description}</Typography>
                  )}
                  <Typography variant="caption" color="text.secondary">
                    {entry.developer ? `${entry.developer} · ` : ''}{entry.ownerEmail || ''}
                  </Typography>
                </Box>
              </Stack>

              <Stack direction="row" spacing={0.5} sx={{ flexShrink: 0 }}>
                <Tooltip title="Öffnen">
                  <IconButton component="a" href={entry.url} target="_blank" rel="noopener noreferrer" color="primary">
                    <OpenIcon />
                  </IconButton>
                </Tooltip>
                <Tooltip title={mayEdit ? 'Bearbeiten' : 'Nur Admins dürfen bearbeiten'}>
                  <span>
                    <IconButton disabled={!mayEdit} onClick={() => { setEditEntry(entry); setSaveError(null); setFormOpen(true); }}>
                      <EditIcon />
                    </IconButton>
                  </span>
                </Tooltip>
                <Tooltip title={mayEdit ? 'Entfernen' : 'Nur Admins dürfen entfernen'}>
                  <span>
                    <IconButton color="error" disabled={!mayEdit} onClick={() => setDeleteTarget(entry)}>
                      <DeleteIcon />
                    </IconButton>
                  </span>
                </Tooltip>
              </Stack>
            </Stack>
          );
        })}
      </Paper>

      <WebAppFormDialog
        open={formOpen}
        entry={editEntry}
        onClose={() => { setFormOpen(false); setEditEntry(null); }}
        onSubmit={handleSubmit}
        saving={saving}
        error={saveError}
      />

      <Dialog open={Boolean(deleteTarget)} onClose={() => !deleting && setDeleteTarget(null)}>
        <DialogTitle sx={{ fontWeight: 900 }}>Web-App entfernen?</DialogTitle>
        <DialogContent>
          <DialogContentText>
            „{deleteTarget?.name}" wird aus dem Verzeichnis entfernt. Die Web-Anwendung selbst bleibt bestehen.
          </DialogContentText>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setDeleteTarget(null)} disabled={deleting} sx={{ fontWeight: 800 }}>Abbrechen</Button>
          <Button color="error" variant="contained" onClick={handleDelete} disabled={deleting}
            sx={{ borderRadius: '8px', fontWeight: 850 }}>
            {deleting ? 'Wird entfernt …' : 'Entfernen'}
          </Button>
        </DialogActions>
      </Dialog>

      <Snackbar open={Boolean(notice)} autoHideDuration={5000} onClose={() => setNotice(null)} message={notice} />
    </Box>
  );
};

export default WebApps;
