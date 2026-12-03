import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@fontsource-variable/manrope'
import './styles/tokens.css'
import './styles/base.css'
import './styles/controls.css'
import './styles/workspace.css'
import './styles/calendar.css'
import './styles/editor.css'
import './styles/dialogs.css'
import './styles/login.css'
import './styles/legal.css'
import App from './App.jsx'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
