import { createTheme } from '@mui/material/styles';

const paletteByMode = (mode) => mode === 'dark' ? {
  default: '#0F1215',
  paper: '#171B1F',
  paperSoft: '#20262B',
  text: '#F6F3EF',
  muted: '#B8B3AD',
  line: 'rgba(232, 222, 214, 0.12)',
} : {
  default: '#F3F5F6',
  paper: '#FFFFFF',
  paperSoft: '#ECEFF1',
  text: '#24272B',
  muted: '#697078',
  line: 'rgba(48, 55, 61, 0.12)',
};

const createSolvexTheme = (mode = 'dark') => {
  const colors = paletteByMode(mode);

  return createTheme({
  palette: {
    mode,
    primary: mode === 'dark' ? {
      main: '#E9A08E',
      dark: '#BE715F',
      light: '#FFD9D0',
      soft: 'rgba(233, 160, 142, 0.12)',
      softStrong: 'rgba(233, 160, 142, 0.18)',
    } : {
      main: '#A65341',
      dark: '#803C30',
      light: '#C97865',
      soft: 'rgba(166, 83, 65, 0.09)',
      softStrong: 'rgba(166, 83, 65, 0.14)',
    },
    secondary: {
      main: mode === 'dark' ? '#A6D1C9' : '#3F6F68',
    },
    error: {
      main: '#B9504C',
    },
    success: {
      main: '#607D66',
    },
    warning: {
      main: '#B8793E',
    },
    background: {
      default: colors.default,
      paper: colors.paper,
      subtle: colors.paperSoft,
    },
    text: {
      primary: colors.text,
      secondary: colors.muted,
    },
  },
  shape: {
    borderRadius: 14,
  },
  typography: {
    fontFamily: '"Inter", "Roboto", "Helvetica", "Arial", sans-serif',
    h4: {
      fontWeight: 850,
      fontSize: '2rem',
      lineHeight: 1.15,
      letterSpacing: '-0.025em',
    },
    h5: {
      fontWeight: 820,
      letterSpacing: '-0.015em',
    },
    button: {
      fontWeight: 750,
    },
    overline: {
      letterSpacing: '0.08em',
      fontWeight: 800,
    },
  },
  components: {
    MuiCssBaseline: {
      styleOverrides: {
        html: {
          background: colors.default,
          colorScheme: mode,
        },
        body: {
          background: colors.default,
          color: colors.text,
          WebkitFontSmoothing: 'antialiased',
        },
      },
    },
    MuiButton: {
      styleOverrides: {
        root: {
          textTransform: 'none',
          borderRadius: '12px',
          minHeight: 40,
          fontWeight: 750,
          boxShadow: 'none',
        },
        contained: {
          background: mode === 'dark' ? '#BE715F' : '#A65341',
          boxShadow: 'none',
          color: '#FFFFFF',
          '&:hover': {
            background: mode === 'dark' ? '#CE806D' : '#803C30',
            boxShadow: 'none',
          },
        },
      },
    },
    MuiPaper: {
      styleOverrides: {
        root: {
          backgroundImage: 'none',
          border: `1px solid ${colors.line}`,
          borderRadius: 16,
          boxShadow: mode === 'dark' ? '0 16px 42px rgba(0, 0, 0, 0.18)' : '0 12px 34px rgba(35, 42, 48, 0.06)',
        },
      },
    },
    MuiTableCell: {
      styleOverrides: {
        root: {
          borderColor: colors.line,
          paddingTop: 13,
          paddingBottom: 13,
        },
        head: {
          color: mode === 'dark' ? '#FFDBD1' : '#9A4E3F',
          fontWeight: 800,
          fontSize: '0.76rem',
          textTransform: 'uppercase',
          letterSpacing: '0.04em',
        },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          borderRadius: 12,
          backgroundColor: mode === 'dark' ? 'rgba(248,245,239,.04)' : '#FFFFFF',
        },
      },
    },
    MuiDialog: {
      styleOverrides: {
        paper: {
          borderRadius: 20,
          boxShadow: mode === 'dark' ? '0 28px 90px rgba(0,0,0,.42)' : '0 28px 90px rgba(32,33,36,.18)',
        },
      },
    },
    MuiChip: {
      styleOverrides: {
        root: {
          fontWeight: 700,
          borderRadius: 999,
        },
      },
    },
    MuiIconButton: {
      styleOverrides: {
        root: {
          borderRadius: 11,
        },
      },
    },
    MuiAlert: {
      styleOverrides: {
        root: {
          borderRadius: 14,
        },
      },
    },
    MuiTableRow: {
      styleOverrides: {
        root: {
          '&.MuiTableRow-hover:hover': {
            backgroundColor: mode === 'dark' ? 'rgba(255,255,255,.035)' : 'rgba(55,62,68,.035)',
          },
        },
      },
    },
  },
  });
};

export default createSolvexTheme;
