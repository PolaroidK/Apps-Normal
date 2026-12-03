import React, { useState, useEffect } from 'react';
import {
  Typography, Box, Paper, Table, TableBody, TableCell,
  TableContainer, TableHead, TableRow, Select, MenuItem,
  CircularProgress, Button, IconButton, Tooltip, Stack, Chip,
  Grid, Alert, Dialog, DialogTitle, DialogContent, DialogActions, TextField, Snackbar
} from '@mui/material';
import {
  DeleteOutline as DeleteIcon,
  Visibility as VisibilityIcon,
  VisibilityOff as VisibilityOffIcon,
  AdminPanelSettingsOutlined as AdminIcon,
  PersonOutline as UserIcon,
  LockOutlined as LockIcon, EditRounded as EditIcon
} from '@mui/icons-material';
import { subscribeToAdminUsers, saveAdminUserName, updateUserRole, deleteUserAccount } from '../services/firebaseService';
import { useAuth } from '../context/AuthContext';
import PageHeader from '../components/PageHeader';
import { maskEmail } from '../services/adminUsers';

const ROLES = ['admin', 'user'];

const formatRole = (role) => role === 'admin' ? 'Admin' : 'User';

const Users = () => {
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [deletingUserId, setDeletingUserId] = useState(null);
  const [visibleEmails, setVisibleEmails] = useState({});
  const { currentUser } = useAuth();
  const [loadError, setLoadError] = useState(null);
  const [nameTarget, setNameTarget] = useState(null);
  const [nameDraft, setNameDraft] = useState('');
  const [nameError, setNameError] = useState(null);
  const [savingName, setSavingName] = useState(false);
  const [notice, setNotice] = useState(null);

  useEffect(() => {
    const unsubscribe = subscribeToAdminUsers((data) => {
      setUsers(data);
      setLoading(false);
    }, () => {
      setLoadError('Die Nutzer und internen Namen konnten nicht geladen werden.');
      setLoading(false);
    });
    return () => unsubscribe();
  }, []);

  const editName = (user) => {
    setNameTarget(user);
    setNameDraft(user.adminName || '');
    setNameError(null);
  };

  const saveName = async () => {
    if (!nameTarget) return;
    setSavingName(true);
    setNameError(null);
    try {
      await saveAdminUserName(nameTarget.id, nameDraft);
      setNotice(nameDraft.trim() ? 'Interner Name wurde gespeichert.' : 'Interner Name wurde entfernt.');
      setNameTarget(null);
    } catch (error) {
      setNameError(error?.message || 'Der interne Name konnte nicht gespeichert werden.');
    } finally {
      setSavingName(false);
    }
  };

  const handleRoleChange = async (userId, newRole) => {
    try {
      await updateUserRole(userId, newRole);
    } catch (err) {
      alert('Fehler beim Ändern der Rolle.');
    }
  };

  const canDeleteUser = (user) => {
    return user.role === 'user' && user.id !== currentUser?.uid;
  };

  const canChangeRole = (user) => {
    return user.role === 'user' && user.id !== currentUser?.uid;
  };

  const toggleEmailVisibility = (userId) => {
    setVisibleEmails((current) => ({
      ...current,
      [userId]: !current[userId],
    }));
  };

  const handleDeleteUser = async (user) => {
    if (!canDeleteUser(user)) return;
    const confirmed = window.confirm(`Diesen Benutzer wirklich löschen?\n\nDer Zugang wird entfernt und der Benutzer kann sich danach nicht mehr anmelden.`);
    if (!confirmed) return;

    try {
      setDeletingUserId(user.id);
      await deleteUserAccount(user.id);
    } catch (err) {
      alert(err?.message || 'Benutzer konnte nicht gelöscht werden.');
    } finally {
      setDeletingUserId(null);
    }
  };

  if (loading) return <Box sx={{ display: 'flex', justifyContent: 'center', mt: 4 }}><CircularProgress /></Box>;

  const adminCount = users.filter((user) => user.role === 'admin').length;
  const userCount = users.filter((user) => (user.role || 'user') === 'user').length;

  return (
    <Box>
      <PageHeader
        title="Nutzer & Zugriff"
        description="Interne Namen vergeben, Nutzerkonten prüfen und Zugänge verwalten. Interne Namen sehen nur Admins."
        icon={<UserIcon />}
      />

      {loadError && <Alert severity="error" sx={{ mb: 2 }}>{loadError}</Alert>}

      <Grid container spacing={2} sx={{ mb: 2.5 }}>
        <Grid item xs={12} md={6}>
          <Paper elevation={0} sx={{ p: 2.25, borderRadius: 2, height: '100%' }}>
            <Stack direction="row" spacing={1.5} alignItems="flex-start">
              <Box sx={{
                width: 36,
                height: 36,
                borderRadius: '8px',
                display: 'grid',
                placeItems: 'center',
                color: 'primary.main',
                bgcolor: (theme) => theme.palette.primary.main + '12',
              }}>
                <AdminIcon fontSize="small" />
              </Box>
              <Box>
                <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 0.5 }}>
                  <Typography variant="subtitle1" sx={{ fontWeight: 900 }}>Admin</Typography>
                  <Chip size="small" label={`${adminCount} aktiv`} sx={{ height: 22, borderRadius: '6px' }} />
                </Stack>
                <Typography variant="body2" color="text.secondary">
                  Darf den Katalog, Bereiche, Nutzerzugänge und interne Namenszuweisungen verwalten.
                </Typography>
              </Box>
            </Stack>
          </Paper>
        </Grid>
        <Grid item xs={12} md={6}>
          <Paper elevation={0} sx={{ p: 2.25, borderRadius: 2, height: '100%' }}>
            <Stack direction="row" spacing={1.5} alignItems="flex-start">
              <Box sx={{
                width: 36,
                height: 36,
                borderRadius: '8px',
                display: 'grid',
                placeItems: 'center',
                color: 'secondary.main',
                bgcolor: (theme) => theme.palette.secondary.main + '14',
              }}>
                <UserIcon fontSize="small" />
              </Box>
              <Box>
                <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 0.5 }}>
                  <Typography variant="subtitle1" sx={{ fontWeight: 900 }}>User</Typography>
                  <Chip size="small" label={`${userCount} aktiv`} sx={{ height: 22, borderRadius: '6px' }} />
                </Stack>
                <Typography variant="body2" color="text.secondary">
                  Darf Apps herunterladen, App-Details ansehen und Bewertungen abgeben. Keine Verwaltungsrechte.
                </Typography>
              </Box>
            </Stack>
          </Paper>
        </Grid>
      </Grid>

      <TableContainer component={Paper} elevation={0} sx={{ borderRadius: 2, overflowX: 'auto' }}>
        <Table>
          <TableHead>
            <TableRow sx={{ bgcolor: (theme) => theme.palette.primary.main + '10' }}>
              <TableCell>Nutzer</TableCell>
              <TableCell sx={{ width: 190 }}>Rolle</TableCell>
              <TableCell sx={{ width: 260 }}>Zugriff</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {users.map((user) => {
              const emailVisible = Boolean(visibleEmails[user.id]);
              const role = user.role || 'user';
              const isSelf = user.id === currentUser?.uid;
              const isAdmin = role === 'admin';

              return (
                <TableRow key={user.id} hover data-testid={`user-row-${user.id}`}>
                  <TableCell>
                    <Stack direction="row" spacing={1.25} alignItems="center">
                      <Tooltip title={emailVisible ? 'E-Mail verbergen' : 'E-Mail anzeigen'}>
                        <IconButton
                          size="small"
                          onClick={() => toggleEmailVisibility(user.id)}
                          sx={{
                            border: (theme) => `1px solid ${theme.palette.divider}`,
                            borderRadius: '8px',
                          }}
                        >
                          {emailVisible ? <VisibilityOffIcon fontSize="small" /> : <VisibilityIcon fontSize="small" />}
                        </IconButton>
                      </Tooltip>
                      <Box sx={{ minWidth: 0 }}>
                        <Stack direction="row" spacing={0.5} alignItems="center">
                          <Typography sx={{ fontWeight: 850 }}>{user.adminName || 'Kein interner Name'}</Typography>
                          <Tooltip title="Internen Namen bearbeiten">
                            <IconButton size="small" aria-label="Internen Namen bearbeiten" onClick={() => editName(user)}>
                              <EditIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        </Stack>
                        {(!user.adminName || emailVisible) && <Typography variant="body1" sx={{ fontWeight: 850, lineHeight: 1.25 }}>
                          {emailVisible ? user.email : maskEmail(user.email)}
                        </Typography>}
                        <Typography variant="caption" color="text.secondary">
                          ID {user.id.slice(0, 8)}...
                        </Typography>
                      </Box>
                    </Stack>
                  </TableCell>
                  <TableCell>
                    <Select
                      size="small"
                      value={role}
                      onChange={(e) => handleRoleChange(user.id, e.target.value)}
                      disabled={!canChangeRole(user)}
                      sx={{ minWidth: 130, borderRadius: '8px', fontWeight: 800 }}
                    >
                      {ROLES.map((roleOption) => (
                        <MenuItem key={roleOption} value={roleOption}>{formatRole(roleOption)}</MenuItem>
                      ))}
                    </Select>
                  </TableCell>
                  <TableCell>
                    <Stack direction="row" spacing={1.25} alignItems="center">
                      {canDeleteUser(user) ? (
                        <Button
                          variant="outlined"
                          color="error"
                          size="small"
                          startIcon={<DeleteIcon />}
                          disabled={deletingUserId === user.id}
                          onClick={() => handleDeleteUser(user)}
                          sx={{ borderRadius: '8px', fontWeight: 800, whiteSpace: 'nowrap' }}
                        >
                          {deletingUserId === user.id ? 'Wird gelöscht...' : 'Zugang löschen'}
                        </Button>
                      ) : (
                        <Chip
                          icon={<LockIcon />}
                          label={isSelf ? 'Eigenes Konto geschützt' : 'Admin geschützt'}
                          size="small"
                          sx={{
                            borderRadius: '6px',
                            fontWeight: 850,
                            color: 'text.secondary',
                            bgcolor: (theme) => theme.palette.mode === 'dark'
                              ? 'rgba(255,255,255,.06)'
                              : 'rgba(32,33,36,.05)',
                            '& .MuiChip-icon': { color: 'text.secondary' },
                          }}
                        />
                      )}
                    </Stack>
                  </TableCell>
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      </TableContainer>
      <Dialog open={Boolean(nameTarget)} onClose={() => { if (!savingName) setNameTarget(null); }} maxWidth="sm" fullWidth>
        <DialogTitle>Internen Namen bearbeiten</DialogTitle>
        <DialogContent>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            {maskEmail(nameTarget?.email)} · ID {nameTarget?.id}
          </Typography>
          {nameError && <Alert severity="error" sx={{ mb: 2 }}>{nameError}</Alert>}
          <TextField autoFocus label="Interner Name" value={nameDraft} fullWidth disabled={savingName}
            onChange={event => setNameDraft(event.target.value)} inputProps={{ maxLength: 80 }}
            helperText="Nur für Admins sichtbar. Leer speichern entfernt die Namenszuweisung." />
        </DialogContent>
        <DialogActions>
          <Button disabled={savingName} onClick={() => setNameTarget(null)}>Abbrechen</Button>
          <Button variant="contained" disabled={savingName} onClick={saveName}>{savingName ? 'Wird gespeichert…' : 'Speichern'}</Button>
        </DialogActions>
      </Dialog>
      <Snackbar open={Boolean(notice)} autoHideDuration={5000} onClose={() => setNotice(null)}
        message={notice} anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }} />
    </Box>
  );
};

export default Users;
