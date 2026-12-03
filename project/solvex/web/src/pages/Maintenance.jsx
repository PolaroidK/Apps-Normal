import React, { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  CircularProgress,
  FormControlLabel,
  FormGroup,
  Paper,
  Stack,
  Switch,
  TextField,
  Typography,
} from '@mui/material';
import {
  BuildCircleRounded as MaintenanceIcon,
  SaveRounded as SaveIcon,
} from '@mui/icons-material';
import {
  saveMaintenanceConfig,
  hashMaintenanceAdminUid,
  subscribeToMaintenanceConfig,
  subscribeToUsers,
} from '../services/firebaseService';
import { useAuth } from '../context/AuthContext';
import PageHeader from '../components/PageHeader';

const DEFAULT_CONFIG = {
  enabled: false,
  title: 'Solvex wird gerade verbessert',
  message: 'Wegen wichtiger Wartungsarbeiten ist Solvex vorübergehend nicht verfügbar. Bitte versuche es später erneut.',
  expectedEnd: '',
  allowedAdminHashes: [],
};

const Maintenance = () => {
  const [config, setConfig] = useState(DEFAULT_CONFIG);
  const [loading, setLoading] = useState(true);
  const [configLoaded, setConfigLoaded] = useState(false);
  const [usersLoaded, setUsersLoaded] = useState(false);
  const [admins, setAdmins] = useState([]);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const { currentUser } = useAuth();

  useEffect(() => {
    const unsubscribeConfig = subscribeToMaintenanceConfig(async (next) => {
      const ownHash = currentUser?.uid ? await hashMaintenanceAdminUid(currentUser.uid) : '';
      setConfig({
        ...DEFAULT_CONFIG,
        ...next,
        allowedAdminHashes: Array.isArray(next.allowedAdminHashes)
          ? next.allowedAdminHashes
          : ownHash ? [ownHash] : [],
      });
      setConfigLoaded(true);
    }, (reason) => {
      setError(`Wartungsstatus konnte nicht geladen werden: ${reason.message}`);
      setConfigLoaded(true);
    });
    const unsubscribeUsers = subscribeToUsers(async (users) => {
      const adminAccounts = users.filter((user) => user.role === 'admin');
      const adminsWithHashes = await Promise.all(adminAccounts.map(async (user) => ({
        ...user,
        maintenanceHash: await hashMaintenanceAdminUid(user.id),
      })));
      setAdmins(adminsWithHashes
        .sort((first, second) => (first.email || '').localeCompare(second.email || '', 'de')));
      setUsersLoaded(true);
    }, (reason) => {
      setError(`Administratoren konnten nicht geladen werden: ${reason.message}`);
      setUsersLoaded(true);
    });
    return () => {
      unsubscribeConfig();
      unsubscribeUsers();
    };
  }, [currentUser?.uid]);

  useEffect(() => {
    setLoading(!(configLoaded && usersLoaded));
  }, [configLoaded, usersLoaded]);

  const toggleAdmin = (hash) => {
    setConfig((current) => ({
      ...current,
      allowedAdminHashes: current.allowedAdminHashes.includes(hash)
        ? current.allowedAdminHashes.filter((entry) => entry !== hash)
        : [...current.allowedAdminHashes, hash],
    }));
  };

  const save = async () => {
    setSaving(true);
    setError('');
    setSuccess('');
    try {
      await saveMaintenanceConfig(config);
      const enabledAdmins = admins.filter((admin) => config.allowedAdminHashes.includes(admin.maintenanceHash)).length;
      setSuccess(config.enabled
        ? `Wartungsmodus ist aktiv. ${enabledAdmins} Admin-Konto${enabledAdmins === 1 ? '' : 'en'} bleibt der Zugriff erlaubt.`
        : 'Wartungsmodus ist ausgeschaltet. Die Android-App ist freigegeben.');
    } catch (reason) {
      setError(`Wartungsstatus konnte nicht gespeichert werden: ${reason.message}`);
    } finally {
      setSaving(false);
    }
  };

  if (loading) {
    return <Box sx={{ display: 'grid', placeItems: 'center', minHeight: 320 }}><CircularProgress /></Box>;
  }

  return (
    <Box sx={{ maxWidth: 920 }}>
      <PageHeader
        title="Wartungsmodus"
        description="Sperrt die Android-App vorübergehend, während die Verwaltung weiter nutzbar bleibt."
        icon={<MaintenanceIcon />}
      />

      <Paper sx={{ p: { xs: 2.25, md: 3.5 }, borderRadius: 2 }}>
        <Stack spacing={2.5}>
          {config.enabled && (
            <Alert severity="warning">
              Der Wartungsmodus ist aktiv. Normale Konten können den App-Katalog nicht verwenden.
            </Alert>
          )}
          {error && <Alert severity="error">{error}</Alert>}
          {success && <Alert severity="success">{success}</Alert>}

          <FormControlLabel
            control={(
              <Switch
                checked={Boolean(config.enabled)}
                onChange={(event) => setConfig((current) => ({ ...current, enabled: event.target.checked }))}
              />
            )}
            label={config.enabled ? 'Wartungsmodus aktiv' : 'Android-App freigegeben'}
          />

          <TextField
            label="Überschrift"
            value={config.title}
            inputProps={{ maxLength: 100 }}
            onChange={(event) => setConfig((current) => ({ ...current, title: event.target.value }))}
            fullWidth
            required
          />
          <TextField
            label="Hinweis für Nutzer"
            value={config.message}
            inputProps={{ maxLength: 600 }}
            onChange={(event) => setConfig((current) => ({ ...current, message: event.target.value }))}
            fullWidth
            required
            multiline
            minRows={4}
          />
          <TextField
            label="Voraussichtliche Freigabe (optional)"
            value={config.expectedEnd}
            inputProps={{ maxLength: 120 }}
            placeholder="z. B. heute gegen 18 Uhr"
            onChange={(event) => setConfig((current) => ({ ...current, expectedEnd: event.target.value }))}
            fullWidth
          />

          <Box
            sx={{
              border: 1,
              borderColor: 'divider',
              borderRadius: 2,
              px: 2,
              py: 1.5,
              bgcolor: 'action.hover',
            }}
          >
            <Typography variant="subtitle1" sx={{ fontWeight: 700 }}>
              Zugriff während der Wartung
            </Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
              Ausgewählte Admins können die Android-App weiter verwenden. Das Konto muss auf dem Gerät bereits angemeldet sein.
            </Typography>
            {admins.length === 0 ? (
              <Typography variant="body2" color="text.secondary">Keine Admin-Konten gefunden.</Typography>
            ) : (
              <FormGroup>
                {admins.map((admin) => (
                  <FormControlLabel
                    key={admin.id}
                    control={(
                      <Checkbox
                        checked={config.allowedAdminHashes.includes(admin.maintenanceHash)}
                        onChange={() => toggleAdmin(admin.maintenanceHash)}
                      />
                    )}
                    label={`${admin.email || admin.id}${admin.id === currentUser?.uid ? ' (dieses Konto)' : ''}`}
                  />
                ))}
              </FormGroup>
            )}
          </Box>

          <Button
            variant="contained"
            size="large"
            startIcon={saving ? <CircularProgress size={18} color="inherit" /> : <SaveIcon />}
            disabled={saving || !config.title.trim() || !config.message.trim()}
            onClick={save}
          >
            {saving ? 'Speichere …' : 'Wartungsstatus speichern'}
          </Button>
        </Stack>
      </Paper>
    </Box>
  );
};

export default Maintenance;
