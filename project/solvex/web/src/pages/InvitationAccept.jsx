import React, { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Container,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import {
  CheckCircleRounded as DoneIcon,
  DownloadRounded as DownloadIcon,
} from '@mui/icons-material';
import { acceptUserInvitation, inspectUserInvitation } from '../services/firebaseService';

const MIN_PASSWORD_LENGTH = 10;

/**
 * Öffentliche Seite zum Einlösen einer Einladung.
 *
 * Bewusst ohne Anmeldung erreichbar: Wer hier landet, hat noch kein Konto. Die
 * Berechtigung ergibt sich allein aus dem Token im Link, und den prüfen die
 * Cloud Functions gegen den gespeicherten Hash.
 *
 * Das Token steht im URL-Fragment (`#token=…`) und nicht im Pfad oder in der
 * Abfrage. Browser senden Fragmente nicht an den Server, es taucht damit in
 * keinem Zugriffsprotokoll auf.
 */
const InvitationAccept = () => {
  const { invitationId } = useParams();
  const [token] = useState(() => new URLSearchParams(window.location.hash.replace(/^#/, '')).get('token') || '');

  const [checking, setChecking] = useState(true);
  const [invitation, setInvitation] = useState(null);
  const [checkError, setCheckError] = useState(null);

  const [password, setPassword] = useState('');
  const [repeat, setRepeat] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState(null);
  const [result, setResult] = useState(null);

  useEffect(() => {
    let active = true;
    (async () => {
      if (!token) {
        setCheckError('Dieser Link ist unvollständig. Bitte verwende den vollständigen Einladungslink.');
        setChecking(false);
        return;
      }
      try {
        const data = await inspectUserInvitation(invitationId, token);
        if (active) setInvitation(data);
      } catch (error) {
        if (active) setCheckError(error?.message || 'Diese Einladung ist ungültig.');
      } finally {
        if (active) setChecking(false);
      }
    })();
    return () => { active = false; };
  }, [invitationId, token]);

  const passwordProblem = (() => {
    if (!password) return null;
    if (password.length < MIN_PASSWORD_LENGTH) return `Mindestens ${MIN_PASSWORD_LENGTH} Zeichen.`;
    if (repeat && password !== repeat) return 'Die Passwörter stimmen nicht überein.';
    return null;
  })();

  const canSubmit = password.length >= MIN_PASSWORD_LENGTH && password === repeat && !submitting;

  const handleSubmit = async (event) => {
    event.preventDefault();
    setSubmitting(true);
    setSubmitError(null);
    try {
      setResult(await acceptUserInvitation(invitationId, token, password));
    } catch (error) {
      setSubmitError(error?.message || 'Die Registrierung ist fehlgeschlagen.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Container maxWidth="sm">
      <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', py: 6 }}>
        <Paper elevation={0} sx={{ p: { xs: 3, md: 5 }, width: '100%', borderRadius: 3 }}>
          <Stack spacing={1} alignItems="center" sx={{ mb: 3 }}>
            <Box component="img" src="/solvex-icon.png?v=8" alt="Solvex"
              sx={{ width: 64, height: 64, borderRadius: '12px', objectFit: 'cover' }} />
            <Typography variant="h5" sx={{ fontWeight: 900 }}>Solvex</Typography>
          </Stack>

          {checking && (
            <Stack alignItems="center" spacing={2} sx={{ py: 4 }}>
              <CircularProgress size={26} />
              <Typography variant="body2" color="text.secondary">Einladung wird geprüft …</Typography>
            </Stack>
          )}

          {!checking && checkError && (
            <Alert severity="error">
              {checkError}
              <Box sx={{ mt: 1 }}>
                Bitte wende dich an die Person, die dich eingeladen hat — sie kann einen neuen Link erzeugen.
              </Box>
            </Alert>
          )}

          {!checking && !checkError && result && (
            <Stack spacing={2} alignItems="center">
              <DoneIcon color="success" sx={{ fontSize: 48 }} />
              <Typography variant="h6" sx={{ fontWeight: 900, textAlign: 'center' }}>
                Dein Konto ist angelegt
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ textAlign: 'center' }}>
                Melde dich in der Solvex-App mit <b>{result.email}</b> und deinem eben vergebenen
                Passwort an.
              </Typography>
              {result.release?.apkUrl && (
                <Button fullWidth variant="contained" size="large" startIcon={<DownloadIcon />}
                  component="a" href={result.release.apkUrl}
                  sx={{ fontWeight: 900, py: 1.25 }}>
                  Solvex {result.release.version} herunterladen
                </Button>
              )}
              <Typography variant="caption" color="text.secondary" sx={{ textAlign: 'center' }}>
                Die Installation einer APK muss auf dem Gerät einmalig erlaubt werden.
              </Typography>
            </Stack>
          )}

          {!checking && !checkError && !result && invitation && (
            <Box component="form" onSubmit={handleSubmit}>
              <Typography variant="body1" sx={{ fontWeight: 800, mb: 0.5 }}>
                {invitation.displayName ? `Hallo ${invitation.displayName},` : 'Willkommen,'}
              </Typography>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
                du wurdest zu Solvex eingeladen. Vergib ein Passwort für <b>{invitation.maskedEmail}</b>,
                um dein Konto anzulegen.
              </Typography>

              {submitError && <Alert severity="error" sx={{ mb: 2 }}>{submitError}</Alert>}

              <Stack spacing={2}>
                <TextField
                  label="Passwort" type="password" required autoFocus autoComplete="new-password"
                  value={password} disabled={submitting}
                  onChange={(e) => setPassword(e.target.value)}
                  error={Boolean(passwordProblem)}
                  helperText={passwordProblem || `Mindestens ${MIN_PASSWORD_LENGTH} Zeichen.`}
                />
                <TextField
                  label="Passwort wiederholen" type="password" required autoComplete="new-password"
                  value={repeat} disabled={submitting}
                  onChange={(e) => setRepeat(e.target.value)}
                />
                <Button type="submit" fullWidth variant="contained" size="large" disabled={!canSubmit}
                  sx={{ fontWeight: 900, py: 1.25 }}>
                  {submitting ? 'Konto wird angelegt …' : 'Konto anlegen'}
                </Button>
              </Stack>

              <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 2 }}>
                Gültig bis {new Date(invitation.expiresAt).toLocaleDateString('de-DE')}.
              </Typography>
            </Box>
          )}
        </Paper>
      </Box>
    </Container>
  );
};

export default InvitationAccept;
