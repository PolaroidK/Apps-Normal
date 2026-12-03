import React, { useState } from 'react';
import { Box, Button, TextField, Typography, Paper, Alert, Container, Stack, Chip } from '@mui/material';
import { useAuth } from '../context/AuthContext';
import { Link as RouterLink, Navigate, useNavigate } from 'react-router-dom';

const Login = () => {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [localError, setLocalError] = useState('');
  const [loading, setLoading] = useState(false);
  const { currentUser, role, login, error } = useAuth();
  const navigate = useNavigate();

  // Bewusst kein useEffect mit navigate: Der lief erst nach dem ersten Rendern,
  // sodass der Login-Screen bei bestehender Sitzung kurz sichtbar wurde.
  if (currentUser && ['admin', 'user'].includes(role)) {
    return <Navigate to={role === 'admin' ? '/apps' : '/windows-apps'} replace />;
  }
  const accessError = currentUser && !['admin', 'user'].includes(role)
    ? 'Dieses Konto hat keinen Zugriff auf das Dashboard.'
    : '';

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLocalError('');
    setLoading(true);
    try {
      const authorized = await login(email, password);
      navigate(authorized.role === 'admin' ? '/apps' : '/windows-apps', { replace: true });
    } catch (err) {
      setLocalError('Anmeldung fehlgeschlagen. Bitte prüfe deine Zugangsdaten.');
      console.error(err);
    }
    setLoading(false);
  };

  return (
    <Container maxWidth="lg">
      <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', py: { xs: 3, md: 6 } }}>
        <Paper
          elevation={0}
          sx={{
            p: { xs: 3, md: 5 },
            width: '100%',
            maxWidth: 900,
            borderRadius: 3,
            display: 'grid',
            gridTemplateColumns: { xs: '1fr', md: '0.82fr 1.18fr' },
            gap: { xs: 3.5, md: 5 },
            backgroundColor: 'background.paper',
          }}
        >
          <Stack spacing={3} justifyContent="space-between">
            <Box>
              <Box
                component="img"
                src="/solvex-icon.png?v=8"
                alt="SolveX"
                sx={{
                  width: 148,
                  height: 148,
                  display: 'block',
                  borderRadius: '14px',
                  objectFit: 'contain',
                  backgroundColor: '#FFFFFF',
                  border: '1px solid',
                  borderColor: 'divider',
                  boxShadow: (theme) => theme.palette.mode === 'dark'
                    ? '0 10px 24px rgba(0,0,0,.20)'
                    : '0 2px 10px rgba(32,33,36,.08)',
                  mb: 3,
                }}
              />
              <Typography variant="h4" sx={{ color: 'text.primary' }}>
                Solvex Appstore
              </Typography>
              <Typography variant="body1" sx={{ mt: 1.5, color: 'text.secondary', maxWidth: 360, lineHeight: 1.65 }}>
                Dein Zugang zu Windows-Anwendungen und zur Verwaltung von APK-Releases und Versionsständen.
              </Typography>
            </Box>
            <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
              {['APK-Releases', 'Rollen', 'Updates'].map((item) => (
                <Chip
                  key={item}
                  label={item}
                  sx={(theme) => ({
                    backgroundColor: 'primary.soft',
                    color: 'primary.main',
                    border: '1px solid',
                    borderColor: theme.palette.mode === 'dark' ? 'rgba(255,180,164,.18)' : 'rgba(154,78,63,.18)',
                    borderRadius: 999,
                  })}
                />
              ))}
            </Stack>
          </Stack>

          <Box>
            <Typography variant="h5" gutterBottom>
              Willkommen zurück
            </Typography>
            <Typography variant="body2" sx={{ color: 'text.secondary', mb: 3 }}>
              Melde dich mit deinem Solvex-Konto an. Du siehst die Windows-Anwendungen deiner freigeschalteten Bereiche; Administratoren verwalten zusätzlich die Kataloge.
            </Typography>

          {(localError || error || accessError) && (
            <Alert severity="error" sx={{ mb: 3 }}>
              {localError || error || accessError}
            </Alert>
          )}

          <form onSubmit={handleSubmit}>
            <TextField
              fullWidth
              label="E-Mail-Adresse"
              variant="outlined"
              margin="normal"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="email"
              InputLabelProps={{ shrink: true }}
              required
            />
            <TextField
              fullWidth
              label="Passwort"
              type="password"
              variant="outlined"
              margin="normal"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              InputLabelProps={{ shrink: true }}
              required
            />
            <Button
              fullWidth
              variant="contained"
              size="large"
              type="submit"
              disabled={loading}
              sx={{ mt: 4, py: 1.35 }}
            >
              {loading ? 'Anmeldung...' : 'Anmelden'}
            </Button>
          </form>
            <Stack direction="row" spacing={1.5} justifyContent="center" sx={{ mt: 2 }}>
              <Button component={RouterLink} to="/impressum" size="small">
                Impressum
              </Button>
              <Button component={RouterLink} to="/datenschutz" size="small">
                Datenschutz
              </Button>
            </Stack>
          </Box>
        </Paper>
      </Box>
    </Container>
  );
};

export default Login;
