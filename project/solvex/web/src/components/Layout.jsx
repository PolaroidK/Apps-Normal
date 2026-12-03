import React, { useState } from 'react';
import {
  AppBar,
  Box,
  Button,
  Divider,
  Drawer,
  IconButton,
  List,
  ListItem,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  Stack,
  ToggleButton,
  ToggleButtonGroup,
  Toolbar,
  Tooltip,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material';
import {
  AppsRounded as AppsIcon,
  BuildCircleRounded as MaintenanceIcon,
  DarkModeRounded as DarkModeIcon,
  DesktopWindowsRounded as WindowsAppsIcon,
  LanguageRounded as WebAppsIcon,
  LightModeRounded as LightModeIcon,
  LockRounded as AreasIcon,
  LogoutRounded as LogoutIcon,
  MenuRounded as MenuIcon,
  PeopleRounded as PeopleIcon,
  PersonAddAlt1Rounded as InvitationsIcon,
  RateReviewRounded as RatingsIcon,
  SettingsSuggestRounded as SystemModeIcon,
} from '@mui/icons-material';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const drawerWidth = 276;

const Layout = ({ colorMode, onColorModeChange }) => {
  const [mobileOpen, setMobileOpen] = useState(false);
  const theme = useTheme();
  const isDesktop = useMediaQuery(theme.breakpoints.up('lg'));
  const { logout, isAdmin, currentUser, role } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const menuItems = [
    ...(isAdmin ? [{ text: 'Apps', icon: <AppsIcon />, path: '/apps' }] : []),
    ...(isAdmin ? [{ text: 'Web-Apps', icon: <WebAppsIcon />, path: '/web-apps' }] : []),
    { text: 'Windows-Apps', icon: <WindowsAppsIcon />, path: '/windows-apps' },
    ...(isAdmin ? [{ text: 'Windows-Bereiche', icon: <AreasIcon />, path: '/windows-bereiche' }] : []),
    ...(isAdmin ? [{ text: 'Bereiche', icon: <AreasIcon />, path: '/bereiche' }] : []),
    ...(isAdmin ? [{ text: 'Bewertungen', icon: <RatingsIcon />, path: '/ratings' }] : []),
    ...(isAdmin ? [{ text: 'Nutzer', icon: <PeopleIcon />, path: '/users' }] : []),
    ...(isAdmin ? [{ text: 'Einladungen', icon: <InvitationsIcon />, path: '/einladungen' }] : []),
    ...(isAdmin ? [{ text: 'Wartung', icon: <MaintenanceIcon />, path: '/wartung' }] : []),
  ];

  const activeItem = menuItems.find((item) => item.path === location.pathname);
  const roleLabel = role === 'admin' ? 'Administrator' : role === 'user' ? 'Nutzer' : 'Angemeldet';

  const navigateTo = (path) => {
    navigate(path);
    setMobileOpen(false);
  };

  const appearanceControls = (
    <Box>
      <Typography
        variant="overline"
        sx={{ display: 'block', mb: 0.75, color: 'text.secondary', fontWeight: 800 }}
      >
        Darstellung
      </Typography>
      <ToggleButtonGroup
        exclusive
        fullWidth
        size="small"
        value={colorMode}
        onChange={(_, value) => value && onColorModeChange(value)}
        aria-label="Farbschema"
        sx={{
          gap: 0.75,
          '& .MuiToggleButton-root': {
            minWidth: 0,
            minHeight: 48,
            px: 0.75,
            py: 0.7,
            gap: 0.4,
            flex: 1,
            flexDirection: 'column',
            border: '1px solid !important',
            borderColor: 'divider !important',
            borderRadius: '12px !important',
            color: 'text.secondary',
            fontSize: '0.68rem',
            fontWeight: 800,
            textTransform: 'none',
            '&.Mui-selected': {
              color: 'primary.main',
              borderColor: 'primary.main !important',
              backgroundColor: 'primary.soft',
            },
          },
        }}
      >
        <ToggleButton value="system" aria-label="Automatisch nach System">
          <SystemModeIcon fontSize="small" />
          Auto
        </ToggleButton>
        <ToggleButton value="light" aria-label="Hell">
          <LightModeIcon fontSize="small" />
          Hell
        </ToggleButton>
        <ToggleButton value="dark" aria-label="Dunkel">
          <DarkModeIcon fontSize="small" />
          Dunkel
        </ToggleButton>
      </ToggleButtonGroup>
    </Box>
  );

  const drawer = (
    <Box sx={{ height: '100%', display: 'flex', flexDirection: 'column', bgcolor: 'background.paper' }}>
      <Stack direction="row" spacing={1.4} alignItems="center" sx={{ px: 2.5, py: 2.25 }}>
        <Box
          component="img"
          src="/solvex-icon.png?v=8"
          alt="Solvex"
          sx={{
            width: 52,
            height: 52,
            borderRadius: '14px',
            objectFit: 'cover',
            border: '1px solid',
            borderColor: 'divider',
            boxShadow: '0 8px 24px rgba(48, 34, 29, 0.10)',
          }}
        />
        <Box sx={{ minWidth: 0 }}>
          <Typography sx={{ fontSize: '1.32rem', lineHeight: 1.05, fontWeight: 900 }}>
            Solvex
          </Typography>
          <Typography sx={{ mt: 0.35, color: 'primary.main', fontSize: '0.78rem', fontWeight: 800 }}>
            {isAdmin ? 'Appstore Verwaltung' : 'Anwendungskatalog'}
          </Typography>
        </Box>
      </Stack>

      <Divider />

      <List sx={{ flex: 1, minHeight: 0, overflowY: 'auto', px: 1.5, py: 1.75 }}>
        {menuItems.map((item) => {
          const selected = location.pathname === item.path;
          return (
            <ListItem key={item.text} disablePadding sx={{ mb: 0.5 }}>
              <ListItemButton
                selected={selected}
                onClick={() => navigateTo(item.path)}
                sx={{
                  minHeight: 48,
                  px: 1.4,
                  borderRadius: '13px',
                  color: selected ? 'primary.main' : 'text.secondary',
                  '&.Mui-selected': {
                    backgroundColor: 'primary.soft',
                    color: 'primary.main',
                    '&:hover': { backgroundColor: 'primary.softStrong' },
                  },
                  '&:hover': { backgroundColor: 'action.hover', color: 'text.primary' },
                }}
              >
                <ListItemIcon sx={{ minWidth: 38, color: 'inherit' }}>{item.icon}</ListItemIcon>
                <ListItemText
                  primary={item.text}
                  primaryTypographyProps={{ fontSize: '0.93rem', fontWeight: selected ? 850 : 700 }}
                />
              </ListItemButton>
            </ListItem>
          );
        })}
      </List>

      <Box sx={{ p: 1.75, borderTop: '1px solid', borderColor: 'divider' }}>
        {appearanceControls}

        <Stack
          direction="row"
          spacing={1}
          alignItems="center"
          sx={{ mt: 1.5, p: 1.2, borderRadius: '13px', bgcolor: 'background.subtle' }}
        >
          <Box
            sx={{
              width: 34,
              height: 34,
              display: 'grid',
              placeItems: 'center',
              flexShrink: 0,
              borderRadius: '11px',
              bgcolor: 'primary.soft',
              color: 'primary.main',
              fontWeight: 900,
            }}
          >
            {(currentUser?.email || 'S').slice(0, 1).toUpperCase()}
          </Box>
          <Box sx={{ minWidth: 0, flex: 1 }}>
            <Typography noWrap title={currentUser?.email || ''} sx={{ fontSize: '0.78rem', fontWeight: 800 }}>
              {currentUser?.email || 'Angemeldet'}
            </Typography>
            <Typography sx={{ color: 'text.secondary', fontSize: '0.7rem', fontWeight: 700 }}>
              {roleLabel}
            </Typography>
          </Box>
          <Tooltip title="Abmelden">
            <IconButton onClick={logout} size="small" color="error" aria-label="Abmelden">
              <LogoutIcon fontSize="small" />
            </IconButton>
          </Tooltip>
        </Stack>
      </Box>
    </Box>
  );

  return (
    <Box sx={{ minHeight: '100vh', bgcolor: 'background.default' }}>
      <AppBar
        position="fixed"
        elevation={0}
        sx={{
          display: { xs: 'block', lg: 'none' },
          color: 'text.primary',
          bgcolor: 'background.paper',
          borderBottom: '1px solid',
          borderColor: 'divider',
        }}
      >
        <Toolbar sx={{ minHeight: '68px !important', px: { xs: 1.5, sm: 2.5 } }}>
          <IconButton edge="start" onClick={() => setMobileOpen(true)} aria-label="Menü öffnen" sx={{ mr: 1 }}>
            <MenuIcon />
          </IconButton>
          <Box component="img" src="/solvex-icon.png?v=8" alt="" sx={{ width: 36, height: 36, borderRadius: '10px', mr: 1.25 }} />
          <Box sx={{ minWidth: 0 }}>
            <Typography sx={{ fontSize: '0.73rem', color: 'text.secondary', lineHeight: 1 }}>Solvex</Typography>
            <Typography noWrap sx={{ fontSize: '1rem', fontWeight: 850 }}>{activeItem?.text || 'Appstore'}</Typography>
          </Box>
          <Button onClick={logout} color="error" startIcon={<LogoutIcon />} sx={{ ml: 'auto' }}>
            Abmelden
          </Button>
        </Toolbar>
      </AppBar>

      <Drawer
        variant="permanent"
        open
        sx={{
          display: { xs: 'none', lg: 'block' },
          width: drawerWidth,
          flexShrink: 0,
          '& .MuiDrawer-paper': {
            width: drawerWidth,
            boxSizing: 'border-box',
            borderRight: '1px solid',
            borderColor: 'divider',
          },
        }}
      >
        {drawer}
      </Drawer>

      <Drawer
        variant="temporary"
        open={!isDesktop && mobileOpen}
        onClose={() => setMobileOpen(false)}
        ModalProps={{ keepMounted: true }}
        sx={{
          display: { xs: 'block', lg: 'none' },
          '& .MuiDrawer-paper': { width: drawerWidth, borderRight: 0 },
        }}
      >
        {drawer}
      </Drawer>

      <Box
        component="main"
        sx={{
          minHeight: '100vh',
          ml: { lg: `${drawerWidth}px` },
          px: { xs: 2, sm: 3, lg: 4 },
          pb: { xs: 3, lg: 5 },
          pt: { xs: '92px', lg: 4 },
        }}
      >
        <Box sx={{ width: '100%', maxWidth: 1540, mx: 'auto' }}>
          <Outlet />
        </Box>
      </Box>
    </Box>
  );
};

export default Layout;
