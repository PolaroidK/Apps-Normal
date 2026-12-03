import React from 'react';
import { Box, CircularProgress, Typography } from '@mui/material';

/**
 * Ladeanzeige, solange die Anmeldung wiederhergestellt wird.
 *
 * Vorher rendert der AuthProvider in dieser Zeit nichts, was als weiße Seite
 * erscheint und – sobald die Rollenprüfung hakte – in den Login-Screen kippte.
 */
const SplashScreen = ({ hint = 'Sitzung wird wiederhergestellt …' }) => (
  <Box
    sx={{
      minHeight: '100vh',
      display: 'grid',
      placeItems: 'center',
      bgcolor: 'background.default',
    }}
  >
    <Box sx={{ display: 'grid', justifyItems: 'center', gap: 2 }}>
      <Box
        component="img"
        src="/solvex-icon.png?v=8"
        alt="Solvex"
        sx={{ width: 72, height: 72, borderRadius: '12px', objectFit: 'cover' }}
      />
      <CircularProgress size={22} />
      <Typography variant="body2" color="text.secondary">
        {hint}
      </Typography>
    </Box>
  </Box>
);

export default SplashScreen;
