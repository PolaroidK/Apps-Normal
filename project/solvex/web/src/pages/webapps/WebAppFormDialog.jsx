import React, { useEffect, useState } from 'react';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
} from '@mui/material';

const EMPTY = { name: '', url: '', category: '', description: '', developer: '' };

/** Kürzel aus dem Namen, wie es die Kachel bei fehlendem Icon anzeigt. */
const initialsFor = (name = '') => {
  const words = name.trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) return '??';
  if (words.length === 1) return words[0].slice(0, 2).toUpperCase();
  return (words[0][0] + words[1][0]).toUpperCase();
};

const normalizeUrl = (value) => {
  const trimmed = value.trim();
  if (!trimmed) return '';
  return /^https?:\/\//i.test(trimmed) ? trimmed : `https://${trimmed}`;
};

const WebAppFormDialog = ({ open, entry, onClose, onSubmit, saving, error }) => {
  const [form, setForm] = useState(EMPTY);
  const [urlError, setUrlError] = useState(null);

  useEffect(() => {
    if (!open) return;
    setUrlError(null);
    setForm(entry
      ? {
          name: entry.name || '',
          url: entry.url || '',
          category: entry.category || '',
          description: entry.description || '',
          developer: entry.developer || '',
        }
      : EMPTY);
  }, [open, entry]);

  const update = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const handleSubmit = () => {
    const url = normalizeUrl(form.url);
    let parsed;
    try {
      parsed = new URL(url);
    } catch {
      setUrlError('Bitte eine gültige Adresse angeben.');
      return;
    }
    // Die Statusprüfung und der Icon-Abgleich lassen ausschließlich https zu.
    if (parsed.protocol !== 'https:') {
      setUrlError('Nur https-Adressen werden unterstützt.');
      return;
    }

    onSubmit({
      name: form.name.trim(),
      url,
      category: form.category.trim(),
      description: form.description.trim(),
      developer: form.developer.trim(),
      initials: initialsFor(form.name),
    });
  };

  const canSubmit = form.name.trim() && form.url.trim() && !saving;

  return (
    <Dialog open={open} onClose={saving ? undefined : onClose} fullWidth maxWidth="sm">
      <DialogTitle sx={{ px: 3, pt: 3, pb: 1.5, fontWeight: 900 }}>
        {entry ? 'Web-App bearbeiten' : 'Web-App hinzufügen'}
      </DialogTitle>
      <DialogContent dividers sx={{ px: 3, bgcolor: 'background.default' }}>
        <Stack spacing={2} sx={{ pt: 1 }}>
          {error && <Alert severity="error">{error}</Alert>}
          <TextField label="Name" required value={form.name} onChange={update('name')} disabled={saving} />
          <TextField
            label="Adresse"
            required
            placeholder="https://beispiel.web.app/"
            value={form.url}
            onChange={update('url')}
            disabled={saving}
            error={Boolean(urlError)}
            helperText={urlError || 'Das Icon wird nach dem Speichern automatisch von dieser Seite geholt.'}
          />
          <TextField label="Kategorie" value={form.category} onChange={update('category')} disabled={saving} />
          <TextField label="Entwickler" value={form.developer} onChange={update('developer')} disabled={saving} />
          <TextField
            label="Beschreibung"
            multiline
            minRows={2}
            value={form.description}
            onChange={update('description')}
            disabled={saving}
          />
        </Stack>
      </DialogContent>
      <DialogActions sx={{ px: 3, py: 2 }}>
        <Button onClick={onClose} disabled={saving} sx={{ fontWeight: 800 }}>Abbrechen</Button>
        <Button
          variant="contained"
          onClick={handleSubmit}
          disabled={!canSubmit}
          sx={{ fontWeight: 850 }}
        >
          {saving ? 'Wird gespeichert …' : 'Speichern'}
        </Button>
      </DialogActions>
    </Dialog>
  );
};

export default WebAppFormDialog;
