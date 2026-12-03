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
]

/**
 * Bricht ab, wenn die Firebase-Konfiguration fehlt.
 *
 * Ohne diese Prüfung läuft der Build durch und erzeugt ein Bundle, in dem die
 * Werte schlicht fehlen. `src/firebase.js` wirft dann erst im Browser beim
 * Start – die Anwendung ist damit vollständig unbrauchbar, ohne dass beim Bauen
 * oder Ausrollen etwas darauf hingewiesen hätte. Genau dieser Fall ist bereits
 * aufgetreten: Ein Deploy hätte die veröffentlichte Fassung durch eine ersetzt,
 * die sich nicht einmal öffnen lässt.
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
      'weil er sonst eine Anwendung erzeugt, die sich im Browser nicht öffnen lässt.',
      '',
      `Fehlend (${fehlend.length}): ${fehlend.join(', ')}`,
      '',
      'Abhilfe: project/plansync/web/.env.example nach project/plansync/web/.env.local kopieren und die Werte des',
      'Firebase-Projekts eintragen. Sie stehen in der Firebase Console unter',
      'Projekteinstellungen und zusätzlich unter /__/firebase/init.json der',
      'ausgelieferten Seite.',
      '',
    ].join('\n')
  )
}

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  firebaseKonfigurationPruefen(mode)

  return {
    plugins: [react()],
    build: {
      outDir: '../../../build/plansync/web',
      emptyOutDir: true,
      rolldownOptions: {
        output: {
          codeSplitting: {
            groups: [
              {
                name: 'react-vendor',
                test: /node_modules[\\/](react|react-dom)[\\/]/,
              },
              {
                name: 'firebase-core',
                test: /node_modules[\\/](@firebase|firebase)[\\/](?!auth|firestore)/,
              },
              {
                name: 'firebase-auth',
                test: /node_modules[\\/]@firebase[\\/]auth/,
              },
              {
                name: 'firebase-firestore',
                test: /node_modules[\\/]@firebase[\\/]firestore/,
              },
              {
                name: 'icons-vendor',
                test: /node_modules[\\/]lucide-react[\\/]/,
              },
            ],
          },
        },
      },
    },
  }
})
