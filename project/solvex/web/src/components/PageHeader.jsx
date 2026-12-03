import React from 'react';
import { Box, Stack, Typography } from '@mui/material';

const PageHeader = ({ title, description, action, icon }) => (
  <Stack
    direction={{ xs: 'column', sm: 'row' }}
    spacing={2}
    alignItems={{ xs: 'stretch', sm: 'flex-start' }}
    justifyContent="space-between"
    sx={{ mb: 3 }}
  >
    <Stack direction="row" spacing={1.5} alignItems="flex-start" sx={{ minWidth: 0 }}>
      {icon && (
        <Box
          sx={{
            width: 44,
            height: 44,
            display: 'grid',
            placeItems: 'center',
            flexShrink: 0,
            borderRadius: '14px',
            bgcolor: 'primary.soft',
            color: 'primary.main',
          }}
        >
          {icon}
        </Box>
      )}
      <Box sx={{ minWidth: 0 }}>
        <Typography variant="h4">{title}</Typography>
        {description && (
          <Typography
            variant="body2"
            color="text.secondary"
            sx={{ mt: 0.75, maxWidth: 760, lineHeight: 1.6 }}
          >
            {description}
          </Typography>
        )}
      </Box>
    </Stack>
    {action && <Box sx={{ flexShrink: 0 }}>{action}</Box>}
  </Stack>
);

export default PageHeader;
