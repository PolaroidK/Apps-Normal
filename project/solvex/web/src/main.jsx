import React, { useEffect, useMemo, useState } from 'react'
import ReactDOM from 'react-dom/client'
import App from './App.jsx'
import { ThemeProvider } from '@mui/material/styles'
import CssBaseline from '@mui/material/CssBaseline'
import createSolvexTheme from './theme'
import { BrowserRouter } from 'react-router-dom'
import './styles.css'

function Root() {
  const [themeMode, setThemeMode] = useState(() => localStorage.getItem('solvexThemeMode') || localStorage.getItem('solvexColorMode') || 'system')
  const [systemMode, setSystemMode] = useState(() => window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light')
  const colorMode = themeMode === 'system' ? systemMode : themeMode
  const theme = useMemo(() => createSolvexTheme(colorMode), [colorMode])

  useEffect(() => {
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)')
    const handleChange = (event) => setSystemMode(event.matches ? 'dark' : 'light')
    mediaQuery.addEventListener('change', handleChange)
    return () => mediaQuery.removeEventListener('change', handleChange)
  }, [])

  useEffect(() => {
    const handleStorage = (event) => {
      if (event.key === 'solvexThemeMode' && event.newValue) {
        setThemeMode(event.newValue)
      }
    }
    window.addEventListener('storage', handleStorage)
    return () => window.removeEventListener('storage', handleStorage)
  }, [])

  const handleColorModeChange = (nextMode) => {
    localStorage.setItem('solvexThemeMode', nextMode)
    localStorage.setItem('solvexColorMode', nextMode)
    setThemeMode(nextMode)
  }

  return (
    <BrowserRouter>
      <ThemeProvider theme={theme}>
        <CssBaseline />
        <App colorMode={themeMode} onColorModeChange={handleColorModeChange} />
      </ThemeProvider>
    </BrowserRouter>
  )
}

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <Root />
  </React.StrictMode>,
)
