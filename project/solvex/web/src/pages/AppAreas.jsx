import React, { useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Autocomplete,
  Checkbox,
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
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import {
  AddRounded as AddIcon,
  DeleteOutlineRounded as DeleteIcon,
  EditRounded as EditIcon,
  LockRounded as AreaIcon,
} from '@mui/icons-material';
import {
  deleteAppArea,
  subscribeToAdminUsers,
  saveAppArea,
  subscribeToAppAreas,
  subscribeToApps,
  subscribeToWindowsApps, subscribeToWindowsAreas, saveWindowsArea, deleteWindowsArea,
} from '../services/firebaseService';
import PageHeader from '../components/PageHeader';
import { adminUserLabel } from '../services/adminUsers';

/**
 * Bereiche mit eingeschränktem Zugang.
 *
 * Ein App-Eintrag trägt in `areaId` entweder den leeren Text – dann sehen ihn
 * alle – oder die Kennung eines Bereichs. Wer einen Bereich sehen darf, wird
 * anhand vorhandener Konten mit ihrem internen Namen ausgewählt. Die registrierte
 * E-Mail-Adresse bleibt ausschließlich der bestehende technische Freigabeschlüssel.
 *
 * Die Cloud Function `syncAppAreaMembers` leitet daraus die Freischaltung im
 * Nutzerdokument und im Auth-Token ab. Bestehende Freigaben vor Registrierung
 * bleiben erhalten und greifen, sobald das Konto entsteht. Neue Mitglieder
 * werden hier ausschließlich aus den vorhandenen Konten ausgewählt.
 *
 * Anders als App-Einträge sind Bereiche nicht an den Besitz gebunden: Jeder
 * Admin darf jeden Bereich pflegen. Wer eine App hineinhängt, muss auch
 * bestimmen können, wer sie sieht - sonst hinge jede Freischaltung an der
 * Verfügbarkeit des Erstellers. Vermerkt bleibt er trotzdem.
 */

const emptyForm = { name: '', description: '', memberEmails: [] };

const AREA_CONFIG = {
  android: { subscribeAreas: subscribeToAppAreas, subscribeApps: subscribeToApps, save: saveAppArea, remove: deleteAppArea, title: 'Bereiche' },
  windows: { subscribeAreas: subscribeToWindowsAreas, subscribeApps: subscribeToWindowsApps, save: saveWindowsArea, remove: deleteWindowsArea, title: 'Windows-Bereiche' },
};

const AppAreas = ({ kind = 'android' }) => {
  const config = AREA_CONFIG[kind];
  const windows = kind === 'windows';
  const [areas, setAreas] = useState([]);
  const [apps, setApps] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);

  const [formOpen, setFormOpen] = useState(false);
  const [editId, setEditId] = useState(null);
  const [formData, setFormData] = useState(emptyForm);
  const [users, setUsers] = useState([]);
  const [loadingUsers, setLoadingUsers] = useState(true);
  const [usersError, setUsersError] = useState(null);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState(null);

  const [deleteTarget, setDeleteTarget] = useState(null);
  const [success, setSuccess] = useState(null);

  useEffect(() => {
    const unsubscribe = config.subscribeAreas((data) => {
      setAreas(data);
      setLoading(false);
    }, (err) => {
      setLoadError('Bereiche konnten nicht geladen werden: ' + err.message);
      setLoading(false);
    });
    return () => unsubscribe();
  }, [config]);

  useEffect(() => {
    // Nur um zu zeigen, wie viele Einträge an einem Bereich hängen. Diese Seite
    // ist Admins vorbehalten, deshalb genügt die uneingeschränkte Abfrage.
    const unsubscribe = config.subscribeApps(setApps, (error) => { setApps([]); setLoadError('Zuordnungen konnten nicht geladen werden: ' + error.message); }, { isAdmin: true });
    return () => unsubscribe();
  }, [config]);

  useEffect(() => subscribeToAdminUsers(data => {
    setUsers(data);
    setLoadingUsers(false);
    setUsersError(null);
  }, () => {
    setLoadingUsers(false);
    setUsersError('Die vorhandenen Nutzer konnten nicht geladen werden.');
  }), []);

  const userOptions = useMemo(() => users.filter(user => user.email).map(user => ({
    ...user, email: user.email.trim().toLowerCase(),
  })).sort((a, b) => adminUserLabel(a).localeCompare(adminUserLabel(b), 'de') || a.id.localeCompare(b.id)), [users]);
  const usersByEmail = useMemo(() => new Map(userOptions.map(user => [user.email, user])), [userOptions]);
  const namesCount = useMemo(() => {
    const counts = new Map();
    userOptions.forEach(user => { if (user.adminName) counts.set(user.adminName, (counts.get(user.adminName) || 0) + 1); });
    return counts;
  }, [userOptions]);
  const memberLabel = (user) => {
    if (!user.adminName || namesCount.get(user.adminName) <= 1) return adminUserLabel(user);
    const prefix = user.id.slice(0, 8);
    const collision = userOptions.some(other => other.id !== user.id && other.adminName === user.adminName && other.id.slice(0, 8) === prefix);
    return `${user.adminName} · ID ${collision ? user.id : prefix}`;
  };
  const optionForEmail = email => usersByEmail.get(email) || { email, id: '', adminName: '', legacy: true };
  const selectedMembers = formData.memberEmails.map(optionForEmail);
  // Bereits vorhandene Freigaben ohne registriertes Konto bleiben erhalten.
  // Sie können bewusst entfernt, aber nicht als neue Konten erfunden werden.
  const memberOptions = [...userOptions, ...selectedMembers.filter(user => user.legacy)];

  const appsPerArea = useMemo(() => {
    const counts = new Map();
    apps.forEach((app) => {
      const areaId = app.areaId || '';
      if (!areaId) return;
      counts.set(areaId, (counts.get(areaId) || 0) + 1);
    });
    return counts;
  }, [apps]);

  const openForm = (area = null) => {
    setFormError(null);
    if (area) {
      setEditId(area.id);
      setFormData({
        name: area.name || '',
        description: area.description || '',
        memberEmails: [...new Set((area.memberEmails || []).map(email => email.trim().toLowerCase()).filter(Boolean))],
      });
    } else {
      setEditId(null);
      setFormData(emptyForm);
    }
    setFormOpen(true);
  };

  const closeForm = (_, reason) => {
    if (reason === 'backdropClick' || saving) return;
    setFormOpen(false);
  };

  const handleSave = async () => {
    if (!formData.name.trim()) {
      setFormError('Der Bereich braucht einen Namen.');
      return;
    }
    setSaving(true);
    setFormError(null);
    try {
      await config.save(formData, editId);
      setSuccess(editId ? 'Bereich wurde gespeichert.' : 'Bereich wurde angelegt.');
      setFormOpen(false);
    } catch (err) {
      setFormError('Speichern fehlgeschlagen: ' + err.message);
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    try {
      await config.remove(deleteTarget.id);
      setSuccess(`Bereich "${deleteTarget.name}" wurde gelöscht.`);
    } catch (err) {
      setLoadError('Löschen fehlgeschlagen: ' + err.message);
    } finally {
      setDeleteTarget(null);
    }
  };

  const deleteBlockedCount = deleteTarget ? (appsPerArea.get(deleteTarget.id) || 0) : 0;

  return (
    <Box>
      <PageHeader
        title={config.title}
        description={windows ? 'Windows-Anwendungen gezielt für ausgewählte Konten freigeben.' : 'Apps, die nur freigeschaltete Konten sehen.'}
        icon={<AreaIcon />}
        action={(
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => openForm()}>
            Bereich anlegen
          </Button>
        )}
      />

      <Alert severity="info" sx={{ mb: 3 }}>
        {windows
          ? 'Windows-Bereiche sind unabhängig vom App-Store. Nur die hier eingetragenen Konten sehen die zugeordneten Windows-Anwendungen. Ohne Freischaltung bleibt der Katalog leer. Dateirechte werden mit dem nächsten Anmeldetoken übernommen.'
          : 'Wer hier nicht eingetragen ist, sieht die zugeordneten Apps auch in Android und Wear OS nicht. Dateirechte werden mit einem frischen Anmeldetoken übernommen, spätestens nach einer Stunde.'}
      </Alert>

      {loadError && <Alert severity="error" sx={{ mb: 3 }}>{loadError}</Alert>}

      {!loading && areas.length === 0 && (
        <Paper sx={{ p: 4, textAlign: 'center' }}>
          <AreaIcon sx={{ fontSize: 48, opacity: 0.3, mb: 1 }} />
          <Typography variant="h6">Noch kein Bereich angelegt</Typography>
          <Typography variant="body2" color="text.secondary">
            {windows ? 'Lege zuerst einen Bereich an. Beim Upload wählst du ihn unter „Sichtbar für“ aus.' : 'Ohne Bereich ist jeder App-Eintrag für alle Konten sichtbar.'}
          </Typography>
        </Paper>
      )}

      <Stack spacing={2}>
        {areas.map((area) => {
          const appCount = appsPerArea.get(area.id) || 0;
          const memberEmails = area.memberEmails || [];
          return (
            <Paper key={area.id} sx={{ p: 2.5, borderRadius: 2 }}>
              <Stack direction="row" alignItems="flex-start" justifyContent="space-between" spacing={2}>
                <Box sx={{ minWidth: 0 }}>
                  <Stack direction="row" alignItems="center" spacing={1} sx={{ mb: 0.5 }}>
                    <AreaIcon fontSize="small" color="primary" />
                    <Typography variant="h6" sx={{ fontWeight: 700 }}>{area.name}</Typography>
                  </Stack>
                  {area.description && (
                    <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
                      {area.description}
                    </Typography>
                  )}
                  <Stack direction="row" spacing={1} sx={{ mb: 1.5 }} flexWrap="wrap" useFlexGap>
                    <Chip size="small" label={`${appCount} ${appCount === 1 ? 'App' : 'Apps'}`} />
                    {area.ownerEmail && (
                      <Chip size="small" variant="outlined" label={`angelegt von ${memberLabel(optionForEmail(area.ownerEmail.trim().toLowerCase()))}`} />
                    )}
                    <Chip
                      size="small"
                      label={`${memberEmails.length} freigeschaltet`}
                      color={memberEmails.length > 0 ? 'primary' : 'default'}
                    />
                  </Stack>
                  <Stack direction="row" spacing={0.5} flexWrap="wrap" useFlexGap>
                    {memberEmails.map((email) => (
                      <Chip key={email} size="small" variant="outlined" label={memberLabel(optionForEmail(email.trim().toLowerCase()))} />
                    ))}
                    {memberEmails.length === 0 && (
                      <Typography variant="caption" color="text.secondary">
                        Niemand freigeschaltet – die Apps in diesem Bereich sieht derzeit nur ein Admin.
                      </Typography>
                    )}
                  </Stack>
                </Box>
                <Stack direction="row" spacing={0.5}>
                  <Tooltip title="Bearbeiten">
                    <IconButton onClick={() => openForm(area)}>
                      <EditIcon />
                    </IconButton>
                  </Tooltip>
                  <Tooltip title="Löschen">
                    <IconButton onClick={() => setDeleteTarget(area)}>
                      <DeleteIcon />
                    </IconButton>
                  </Tooltip>
                </Stack>
              </Stack>
            </Paper>
          );
        })}
      </Stack>

      <Dialog open={formOpen} onClose={closeForm} maxWidth="sm" fullWidth>
        <DialogTitle>{editId ? 'Bereich bearbeiten' : 'Bereich anlegen'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            {formError && <Alert severity="error">{formError}</Alert>}
            <TextField
              label="Name"
              fullWidth
              value={formData.name}
              onChange={(event) => setFormData({ ...formData, name: event.target.value })}
              helperText={windows ? 'Wird beim Windows-Upload unter „Sichtbar für“ angeboten.' : 'Erscheint in der Android-App als Überschrift des Bereichs.'}
            />
            <TextField
              label="Beschreibung"
              fullWidth
              multiline
              rows={2}
              value={formData.description}
              onChange={(event) => setFormData({ ...formData, description: event.target.value })}
            />

            <Box>
              <Typography variant="subtitle2" sx={{ mb: 1 }}>Freigeschaltete Konten</Typography>
              <Autocomplete
                multiple disableCloseOnSelect
                options={memberOptions}
                value={selectedMembers}
                loading={loadingUsers}
                disabled={saving || loadingUsers || Boolean(usersError)}
                isOptionEqualToValue={(option, value) => option.email === value.email}
                getOptionLabel={memberLabel}
                getOptionDisabled={option => Boolean(option.legacy)}
                onChange={(_, selected) => setFormData(previous => ({ ...previous, memberEmails: selected.map(user => user.email) }))}
                noOptionsText="Keine passenden vorhandenen Nutzer"
                loadingText="Nutzer werden geladen…"
                renderOption={(props, option, { selected }) => (
                  <li {...props} key={option.email}>
                    <Checkbox checked={selected} size="small" sx={{ mr: 1 }} />
                    <Box>
                      <Typography>{memberLabel(option)}</Typography>
                      {option.legacy && <Typography variant="caption">Noch kein registriertes Konto</Typography>}
                    </Box>
                  </li>
                )}
                renderTags={(selected, getTagProps) => selected.map((option, index) => {
                  const { key, ...props } = getTagProps({ index });
                  return <Chip key={key} {...props} label={memberLabel(option)} />;
                })}
                renderInput={params => <TextField {...params} label="Vorhandene Nutzer auswählen"
                  helperText="Interne Namen vergibst du unter Nutzer. Die Zuordnung wird erst mit Speichern übernommen." />}
              />
              {usersError && <Alert severity="error" sx={{ mt: 1 }}>{usersError}</Alert>}
            </Box>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setFormOpen(false)} disabled={saving}>Abbrechen</Button>
          <Button variant="contained" onClick={handleSave} disabled={saving || loadingUsers || Boolean(usersError)}>
            {saving ? 'Wird gespeichert...' : 'Speichern'}
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={Boolean(deleteTarget)} onClose={() => setDeleteTarget(null)}>
        <DialogTitle>Bereich löschen?</DialogTitle>
        <DialogContent>
          <DialogContentText>
            {deleteBlockedCount > 0
              ? `An diesem Bereich hängen noch ${deleteBlockedCount} App-Einträge. Sie wären danach für niemanden mehr sichtbar, auch nicht für dich als Admin im Store. Weise die Einträge zuerst einem anderen Bereich zu oder gib sie frei.`
              : `"${deleteTarget?.name}" wird gelöscht. Die Freischaltungen der eingetragenen Konten entfallen damit.`}
          </DialogContentText>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDeleteTarget(null)}>Abbrechen</Button>
          <Button color="error" onClick={handleDelete} disabled={deleteBlockedCount > 0}>
            Löschen
          </Button>
        </DialogActions>
      </Dialog>

      <Snackbar
        open={Boolean(success)}
        autoHideDuration={4000}
        onClose={() => setSuccess(null)}
        message={success}
      />
    </Box>
  );
};

export default AppAreas;
