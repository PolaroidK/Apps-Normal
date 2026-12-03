import { createRoot } from 'react-dom/client'
import '@fontsource-variable/manrope'
import '../../../src/styles/tokens.css'
import '../../../src/styles/base.css'
import '../../../src/styles/controls.css'
import '../../../src/styles/workspace.css'
import '../../../src/styles/calendar.css'
import '../../../src/styles/dialogs.css'
import Preview from './Preview.jsx'

document.documentElement.dataset.colorScheme = new URLSearchParams(location.search).get('mode') === 'dark' ? 'dark' : 'light'
createRoot(document.getElementById('root')).render(<Preview />)
