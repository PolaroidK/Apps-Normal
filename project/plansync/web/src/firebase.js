import { initializeApp } from 'firebase/app'
import { connectAuthEmulator, getAuth } from 'firebase/auth'
import { connectFirestoreEmulator, getFirestore } from 'firebase/firestore'

function requireFirebaseEnv(name) {
  const value = import.meta.env[name]
  if (!value) {
    throw new Error(`Fehlende Firebase-Konfiguration: ${name}`)
  }
  return value
}

const firebaseConfig = {
  apiKey: requireFirebaseEnv('VITE_FIREBASE_API_KEY'),
  authDomain: requireFirebaseEnv('VITE_FIREBASE_AUTH_DOMAIN'),
  projectId: requireFirebaseEnv('VITE_FIREBASE_PROJECT_ID'),
  storageBucket: requireFirebaseEnv('VITE_FIREBASE_STORAGE_BUCKET'),
  messagingSenderId: requireFirebaseEnv('VITE_FIREBASE_MESSAGING_SENDER_ID'),
  appId: requireFirebaseEnv('VITE_FIREBASE_APP_ID'),
  // Optional: Die Web-App nutzt kein Analytics; ein vorhandener Wert schadet nicht.
  ...(import.meta.env.VITE_FIREBASE_MEASUREMENT_ID ? { measurementId: import.meta.env.VITE_FIREBASE_MEASUREMENT_ID } : {}),
}

const app = initializeApp(firebaseConfig)

export const firebaseProjectId = firebaseConfig.projectId
export const auth = getAuth(app)
export const db = getFirestore(app)

// Ausschließlich im Entwicklungsserver und nur mit expliziter Demo-Konfiguration.
if (import.meta.env.DEV && import.meta.env.VITE_USE_FIREBASE_EMULATORS === 'true') {
  if (!firebaseConfig.projectId.startsWith('demo-')) throw new Error('Emulatortests benötigen ein Demo-Projekt.')
  connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true })
  connectFirestoreEmulator(db, '127.0.0.1', 8080)
}
