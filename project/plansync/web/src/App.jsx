import { useEffect, useState } from 'react'
import { onAuthStateChanged } from 'firebase/auth'
import { auth } from './firebase.js'
import LegalPage from './components/LegalPage.jsx'
import LoginView from './components/LoginView.jsx'
import PlanSyncWorkspace from './PlanSyncWorkspace.jsx'
import useColorScheme from './hooks/useColorScheme.js'

const LEGAL_PATHS = new Set(['/impressum', '/datenschutz'])

/** Ohne Anmeldung gilt die Systemdarstellung; danach die Einstellung aus dem Profil. */
function SystemScheme({ children }) {
  useColorScheme(null)
  return children
}

/** Ein Kontowechsel verwirft auch offene Editoren, Exporte und Kopplungscodes. */
export default function App() {
  const [session, setSession] = useState({ loading: true, user: null })
  useEffect(() => onAuthStateChanged(auth, (user) => setSession({ loading: false, user })), [])
  const path = window.location.pathname
  if (LEGAL_PATHS.has(path)) return <SystemScheme><LegalPage page={path} /></SystemScheme>
  if (session.loading) return <SystemScheme><main aria-busy="true" className="loading-screen">PlanSync wird geladen …</main></SystemScheme>
  if (!session.user) return <SystemScheme><LoginView /></SystemScheme>
  return <PlanSyncWorkspace authUser={session.user} key={session.user.uid} />
}
