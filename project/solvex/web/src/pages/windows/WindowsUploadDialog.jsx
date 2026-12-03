import React, { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  LinearProgress,
  MenuItem,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { UploadFileRounded as UploadIcon } from '@mui/icons-material';
import {
  ACCEPTED_EXTENSIONS,
  formatBytes,
  suggestNameFromFile,
  validateArchive,
} from './windowsArchive';
import { CATEGORIES } from '../../services/catalogCategories';

const EMPTY_FORM = { name: '', version: '', description: '', category: 'System', areaId: '' };

/**
 * Dialog zum Ablegen und Bearbeiten einer Windows-Anwendung.
 *
 * Beim Bearbeiten ist die Datei optional: Wer nur die Beschreibung ändern will,
 * soll nicht das ganze Archiv erneut hochladen müssen. Wird doch eine Datei
 * gewählt, ersetzt sie die bisherige.
 *
 * Der eigentliche Upload liegt beim Aufrufer; diese Komponente sammelt nur die
 * Eingaben und zeigt den Fortschritt.
 */
const WindowsUploadDialog = ({ open, entry, onClose, onSubmit, uploading, progress, error, areas = [] }) => {
  const [form, setForm] = useState(EMPTY_FORM);
  const [file, setFile] = useState(null);
  const [fileError, setFileError] = useState(null);

  const bearbeiten = Boolean(entry);

  useEffect(() => {
    if (!open) return;
    setFile(null);
    setFileError(null);
    setForm(entry
      ? {
          name: entry.name || '',
          version: entry.version || '',
          description: entry.description || '',
          category: entry.category || 'System',
          areaId: entry.areaId || '',
        }
      : EMPTY_FORM);
  }, [open, entry]);

  const handleClose = (_event, reason) => {
    // Während des Uploads nicht versehentlich schließen.
    if (uploading || reason === 'backdropClick') return;
    onClose();
  };

  const handleFileChange = (event) => {
    const selected = event.target.files?.[0] || null;
    const problem = validateArchive(selected);
    setFileError(problem);
    setFile(problem ? null : selected);

    // Anzeigename nur vorschlagen, wenn noch keiner gesetzt ist.
    if (!problem && selected && !form.name.trim()) {
      setForm((prev) => ({ ...prev, name: suggestNameFromFile(selected.name) }));
    }
  };

  // Beim Anlegen ist die Datei Pflicht, beim Bearbeiten nicht.
  const canSubmit = form.name.trim().length > 0 && form.version.trim().length > 0 && areas.some(area => area.id === form.areaId) && !fileError && !uploading && (bearbeiten || Boolean(file));

  return (
    <Dialog open={open} onClose={handleClose} fullWidth maxWidth="sm">
      <DialogTitle sx={{ px: 3, pt: 3, pb: 1.5, fontWeight: 900 }}>
        {bearbeiten ? 'Windows-Anwendung bearbeiten' : 'Windows-Anwendung ablegen'}
      </DialogTitle>
      <DialogContent dividers sx={{ px: 3, bgcolor: 'background.default' }}>
        <Stack spacing={2} sx={{ pt: 1 }}>
          {error && <Alert severity="error">{error}</Alert>}

          {bearbeiten && (
            <Alert severity="info">
              Aktuell hinterlegt: <b>{entry.fileName || 'Archiv'}</b> ({formatBytes(entry.sizeBytes)}).
              Wähle nur dann eine Datei, wenn du sie durch eine neue Version ersetzen willst.
            </Alert>
          )}

          <Button
            component="label"
            variant="outlined"
            startIcon={<UploadIcon />}
            disabled={uploading}
            sx={{ fontWeight: 850, py: 1.25 }}
          >
            {file
              ? 'Andere Datei wählen'
              : bearbeiten ? 'Neue Version wählen (optional)' : 'Datei wählen (ZIP oder EXE)'}
            <input
              type="file"
              hidden
              accept={ACCEPTED_EXTENSIONS.join(',')}
              onChange={handleFileChange}
            />
          </Button>

          {fileError && <Alert severity="warning">{fileError}</Alert>}

          {file && (
            <Box sx={{ px: 1.5, py: 1, borderRadius: 1, bgcolor: 'background.subtle' }}>
              <Typography variant="body2" sx={{ fontWeight: 800 }}>{file.name}</Typography>
              <Typography variant="caption" color="text.secondary">
                {formatBytes(file.size)}{bearbeiten ? ' · ersetzt die bisherige Datei' : ''}
              </Typography>
            </Box>
          )}

          <TextField
            label="Name"
            required
            value={form.name}
            disabled={uploading}
            onChange={(event) => setForm((prev) => ({ ...prev, name: event.target.value }))}
          />
          <TextField
            label="Version"
            required
            placeholder="z. B. 1.0"
            value={form.version}
            disabled={uploading}
            onChange={(event) => setForm((prev) => ({ ...prev, version: event.target.value }))}
          />
          <TextField label="Kategorie" select required value={form.category} disabled={uploading}
            onChange={event => setForm(prev => ({ ...prev, category: event.target.value }))}>
            {CATEGORIES.map(category => <MenuItem key={category} value={category}>{category}</MenuItem>)}
          </TextField>
          <TextField label="Sichtbar für" select required value={form.areaId} disabled={uploading}
            helperText={areas.length ? 'Nur freigeschaltete Konten dieses Windows-Bereichs können die Anwendung sehen und herunterladen.' : 'Lege zuerst unter Windows-Bereiche einen Bereich an.'}
            onChange={event => setForm(prev => ({ ...prev, areaId: event.target.value }))}>
            <MenuItem value="" disabled>Windows-Bereich auswählen</MenuItem>
            {form.areaId && !areas.some(area => area.id === form.areaId) && <MenuItem value={form.areaId} disabled>Bereich nicht mehr vorhanden</MenuItem>}
            {areas.map(area => <MenuItem key={area.id} value={area.id}>{area.name}</MenuItem>)}
          </TextField>
          <TextField
            label="Beschreibung"
            multiline
            minRows={2}
            value={form.description}
            disabled={uploading}
            onChange={(event) => setForm((prev) => ({ ...prev, description: event.target.value }))}
          />

          {uploading && (
            <Box>
              <LinearProgress variant="determinate" value={progress} sx={{ borderRadius: 1 }} />
              <Typography variant="caption" color="text.secondary">
                Wird hochgeladen … {Math.round(progress)} %
              </Typography>
            </Box>
          )}
        </Stack>
      </DialogContent>
      <DialogActions sx={{ px: 3, py: 2 }}>
        <Button onClick={handleClose} disabled={uploading} sx={{ fontWeight: 800 }}>
          Abbrechen
        </Button>
        <Button
          variant="contained"
          disabled={!canSubmit}
          onClick={() => onSubmit(file, form)}
          sx={{ fontWeight: 850 }}
        >
          {bearbeiten ? 'Speichern' : 'Ablegen'}
        </Button>
      </DialogActions>
    </Dialog>
  );
};

export default WindowsUploadDialog;
