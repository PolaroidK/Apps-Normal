import React, { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  MenuItem,
  Paper,
  Snackbar,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import {
  ContentCopyRounded as CopyIcon,
  DeleteOutlineRounded as DeleteIcon,
  BlockRounded as RevokeIcon,
  AutorenewRounded as RenewIcon,
  PersonAddAlt1Rounded as InviteIcon,
  RefreshRounded as RefreshIcon,
} from '@mui/icons-material';
import {
  createUserInvitation,
  listUserInvitations,
  manageUserInvitation,
} from '../services/firebaseService';
import PageHeader from '../components/PageHeader';

/**
 * Einladungsverwaltung.
 *
 * Nur Admins gelangen hierher; die Cloud Functions prüfen die Rolle zusätzlich
 * serverseitig. Der Einladungslink erscheint genau einmal – nach dem Anlegen –,
 * weil in Firestore ausschließlich der Hash des Tokens liegt. Geht er verloren,
 * hilft nur „Erneuern".
 */
const STATUS_LABELS = {
  pending: { text: 'Offen', color: 'info' },
  accepted: { text: 'Eingelöst', color: 'success' },
  expired: { text: 'Abgelaufen', color: 'warning' },
  revoked: { text: 'Widerrufen', color: 'default' },
  processing: { text: 'Wird eingelöst', color: 'secondary' },
};

const formatDate = (iso) => (iso ? new Date(iso).toLocaleDateString('de-DE') : '—');

const Invitations = () => {
  const [invitations, setInvitations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(null);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [form, setForm] = useState({ email: '', displayName: '', expiresInDays: 7 });
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState(null);
  const [createdLink, setCreatedLink] = useState(null);

  const [busyId, setBusyId] = useState(null);
  const [notice, setNotice] = useState(null);

  const reload = async () => {
    setLoading(true);
    try {
      setInvitations(await listUserInvitations());
      setLoadError(null);
    } catch (error) {
      setLoadError(error?.message || 'Die Einladungen konnten nicht geladen werden.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { reload(); }, []);

  const handleCreate = async () => {
    setCreating(true);
    setCreateError(null);
    try {
      const result = await createUserInvitation({
        email: form.email.trim(),
        displayName: form.displayName.trim(),
        expiresInDays: Number(form.expiresInDays) || 7,
      });
      setCreatedLink(result);
      setForm({ email: '', displayName: '', expiresInDays: 7 });
      await reload();
    } catch (error) {
      setCreateError(error?.message || 'Die Einladung konnte nicht erstellt werden.');
    } finally {
      setCreating(false);
    }
  };

  const handleAction = async (invitation, action) => {
    setBusyId(invitation.id);
    try {
      const result = await manageUserInvitation(invitation.id, action, 7);
      if (action === 'renew' && result?.invitationUrl) {
        setCreatedLink(result);
      } else {
        setNotice(action === 'revoke' ? 'Einladung widerrufen.' : 'Einladung gelöscht.');
      }
      await reload();
    } catch (error) {
      setNotice(error?.message || 'Aktion fehlgeschlagen.');
    } finally {
      setBusyId(null);
    }
  };

  const copyLink = async (url) => {
    try {
      await navigator.clipboard.writeText(url);
      setNotice('Link kopiert.');
    } catch {
      setNotice('Kopieren nicht möglich. Bitte den Link manuell markieren.');
    }
  };

  return (
    <Box>
      <PageHeader
        title="Einladungen"
        description="Lade neue Nutzer ein. Sie registrieren sich über den Link selbst und erhalten die Solvex-App."
        icon={<InviteIcon />}
      />

      {loadError && <Alert severity="error" sx={{ mb: 2 }}>{loadError}</Alert>}

      <Paper elevation={0} sx={{ borderRadius: 2, overflow: 'hidden' }}>
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={1} alignItems={{ xs: 'stretch', md: 'center' }}
          justifyContent="space-between"
          sx={{ px: 2, py: 1.5, borderBottom: '1px solid', borderColor: 'divider',
                bgcolor: (theme) => theme.palette.primary.main + '06' }}>
          <Stack direction="row" spacing={1} alignItems="center">
            <InviteIcon fontSize="small" color="primary" />
            <Typography sx={{ fontWeight: 900 }}>
              {loading ? 'Wird geladen …' : `${invitations.length} Einladungen`}
            </Typography>
          </Stack>
          <Stack direction="row" spacing={1}>
            <Button size="small" startIcon={<RefreshIcon />} onClick={reload} disabled={loading}
              sx={{ borderRadius: '8px', fontWeight: 850 }}>Aktualisieren</Button>
            <Button size="small" variant="contained" startIcon={<InviteIcon />}
              onClick={() => { setCreateError(null); setDialogOpen(true); }}
              sx={{ borderRadius: '8px', fontWeight: 850 }}>Einladen</Button>
          </Stack>
        </Stack>

        {!loading && invitations.length === 0 && (
          <Box sx={{ px: 2, py: 5, textAlign: 'center' }}>
            <Typography sx={{ fontWeight: 800, mb: 0.5 }}>Noch keine Einladung</Typography>
            <Typography variant="body2" color="text.secondary">
              Über „Einladen" verschickst du einen Registrierungslink.
            </Typography>
          </Box>
        )}

        {invitations.map((invitation) => {
          const status = STATUS_LABELS[invitation.status] || STATUS_LABELS.pending;
          const offen = invitation.status === 'pending' || invitation.status === 'expired';
          return (
            <Stack key={invitation.id} direction={{ xs: 'column', sm: 'row' }} spacing={{ xs: 1, sm: 2 }}
              alignItems={{ xs: 'flex-start', sm: 'center' }} justifyContent="space-between"
              sx={{ px: 2, py: 1.5, borderBottom: '1px solid', borderColor: 'divider',
                    '&:last-of-type': { borderBottom: 'none' } }}>
              <Box sx={{ minWidth: 0 }}>
                <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap">
                  <Typography sx={{ fontWeight: 850 }} noWrap>{invitation.email}</Typography>
                  <Chip size="small" color={status.color} label={status.text} sx={{ fontWeight: 800 }} />
                </Stack>
                <Typography variant="caption" color="text.secondary">
                  {invitation.displayName ? `${invitation.displayName} · ` : ''}
                  eingeladen am {formatDate(invitation.createdAt)}
                  {invitation.status === 'accepted'
                    ? ` · eingelöst am ${formatDate(invitation.acceptedAt)}`
                    : ` · gültig bis ${formatDate(invitation.expiresAt)}`}
                </Typography>
              </Box>

              <Stack direction="row" spacing={0.5} sx={{ flexShrink: 0 }}>
                <Tooltip title="Neuen Link erzeugen">
                  <span>
                    <IconButton disabled={!offen || busyId === invitation.id}
                      onClick={() => handleAction(invitation, 'renew')}><RenewIcon /></IconButton>
                  </span>
                </Tooltip>
                <Tooltip title="Widerrufen">
                  <span>
                    <IconButton disabled={!offen || busyId === invitation.id}
                      onClick={() => handleAction(invitation, 'revoke')}><RevokeIcon /></IconButton>
                  </span>
                </Tooltip>
                <Tooltip title="Löschen">
                  <span>
                    <IconButton color="error" disabled={busyId === invitation.id}
                      onClick={() => handleAction(invitation, 'delete')}><DeleteIcon /></IconButton>
                  </span>
                </Tooltip>
              </Stack>
            </Stack>
          );
        })}
      </Paper>

      <Dialog open={dialogOpen} onClose={() => !creating && setDialogOpen(false)} fullWidth maxWidth="sm">
        <DialogTitle sx={{ fontWeight: 900 }}>Nutzer einladen</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ pt: 1 }}>
            {createError && <Alert severity="error">{createError}</Alert>}
            <TextField label="E-Mail" type="email" required value={form.email} disabled={creating}
              onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))} />
            <TextField label="Name für die Einladung" helperText="Diese Anrede ist für die eingeladene Person sichtbar." value={form.displayName} disabled={creating}
              onChange={(e) => setForm((p) => ({ ...p, displayName: e.target.value }))} />
            <TextField select label="Gültigkeit" value={form.expiresInDays} disabled={creating}
              onChange={(e) => setForm((p) => ({ ...p, expiresInDays: e.target.value }))}>
              {[1, 3, 7, 14].map((d) => (
                <MenuItem key={d} value={d}>{d} {d === 1 ? 'Tag' : 'Tage'}</MenuItem>
              ))}
            </TextField>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button onClick={() => setDialogOpen(false)} disabled={creating} sx={{ fontWeight: 800 }}>Abbrechen</Button>
          <Button variant="contained" onClick={handleCreate} disabled={creating || !form.email.trim()}
            sx={{ borderRadius: '8px', fontWeight: 850 }}>
            {creating ? 'Wird erstellt …' : 'Einladung erstellen'}
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog open={Boolean(createdLink)} onClose={() => { setCreatedLink(null); setDialogOpen(false); }} fullWidth maxWidth="sm">
        <DialogTitle sx={{ fontWeight: 900 }}>Einladung</DialogTitle>
        <DialogContent>
          <Alert severity={createdLink?.mailStatus === 'sent' ? 'success' : 'warning'} sx={{ mb: 2 }}>
            {createdLink?.mailStatus === 'sent'
              ? 'Die Einladungsmail mit solvex.apk wurde an den Mailserver übergeben.'
              : 'Der Mailversand wurde nicht bestätigt. Du kannst den Link kopieren und selbst weitergeben oder die Einladung später erneuern.'}
          </Alert>
          <Alert severity="info" sx={{ mb: 2 }}>
            Dieser Link erscheint nur jetzt. In der Datenbank liegt lediglich sein Hash, er lässt sich
            später nicht erneut anzeigen — nur neu erzeugen.
          </Alert>
          <Typography variant="body2" sx={{ mb: 1 }}>
            Für <b>{createdLink?.email}</b>, gültig bis {formatDate(createdLink?.expiresAt)}.
          </Typography>
          <Stack direction="row" spacing={1} alignItems="flex-start">
            <TextField fullWidth multiline value={createdLink?.invitationUrl || ''}
              InputProps={{ readOnly: true, sx: { fontFamily: 'monospace', fontSize: '0.8rem' } }} />
            <Tooltip title="Kopieren">
              <IconButton color="primary" onClick={() => copyLink(createdLink?.invitationUrl)}>
                <CopyIcon />
              </IconButton>
            </Tooltip>
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2 }}>
          <Button variant="contained" onClick={() => { setCreatedLink(null); setDialogOpen(false); }}
            sx={{ borderRadius: '8px', fontWeight: 850 }}>Fertig</Button>
        </DialogActions>
      </Dialog>

      <Snackbar open={Boolean(notice)} autoHideDuration={4000} onClose={() => setNotice(null)} message={notice} />
    </Box>
  );
};

export default Invitations;
