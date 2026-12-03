import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

/**
 * Firebase-Werte, die `src/firebase.js` beim Start verlangt.
 *
 * Die Liste steht bewusst hier und nicht nur in `.env.example`: Nur so lässt
 * sich das Fehlen erkennen, bevor ein Artefakt entsteht.
 */
const ERFORDERLICHE_ENV = [
  'VITE_FIREBASE_API_KEY',
  'VITE_FIREBASE_AUTH_DOMAIN',
  'VITE_FIREBASE_PROJECT_ID',
  'VITE_FIREBASE_STORAGE_BUCKET',
  'VITE_FIREBASE_MESSAGING_SENDER_ID',
  'VITE_FIREBASE_APP_ID',
  'VITE_FIREBASE_MEASUREMENT_ID',
]

/**
 * Bricht ab, wenn die Firebase-Konfiguration fehlt.
 *
 * Ohne diese Prüfung läuft der Build durch und erzeugt ein Bundle, in dem die
 * Werte schlicht fehlen. `src/firebase.js` wirft dann erst im Browser beim
 * Start – das Dashboard ist damit unbrauchbar, ohne dass beim Bauen oder
 * Ausrollen etwas darauf hingewiesen hätte.
 *
 * Ein fehlgeschlagener Build ist an dieser Stelle das gewünschte Verhalten.
 */
const firebaseKonfigurationPruefen = (mode) => {
  const env = loadEnv(mode, process.cwd(), '')
  const fehlend = ERFORDERLICHE_ENV.filter((name) => !env[name])
  if (fehlend.length === 0) return

  throw new Error(
    [
      '',
      'Die Firebase-Konfiguration ist unvollständig. Der Build wurde abgebrochen,',
      'weil er sonst ein Dashboard erzeugt, das sich im Browser nicht öffnen lässt.',
      '',
      `Fehlend (${fehlend.length}): ${fehlend.join(', ')}`,
      '',
      'Abhilfe: web/.env.example nach web/.env.local kopieren',
      'und die Werte des Firebase-Projekts eintragen. Sie stehen in der Firebase',
      'Console unter Projekteinstellungen und zusätzlich unter',
      '/__/firebase/init.json der ausgelieferten Seite.',
      '',
    ].join('\n')
  )
}

// https://vitejs.dev/config/
export default defineConfig(({ mode }) => {
  firebaseKonfigurationPruefen(mode)

  return {
    plugins: [react()],
    build: {
      outDir: '../../../build/solvex/web',
      emptyOutDir: true,
    },
  }
})
