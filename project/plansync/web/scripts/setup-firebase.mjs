import { existsSync, readFileSync, writeFileSync } from 'node:fs'

const destination = new URL('../.env.local', import.meta.url)
const checkSource = process.argv.includes('--check-source')
if (existsSync(destination) && !checkSource) {
  console.log('Vorhandene lokale Webkonfiguration bleibt erhalten.')
} else {
  const project = JSON.parse(readFileSync(new URL('../../.firebaserc', import.meta.url), 'utf8')).projects.default
  if (!/^[a-z][a-z0-9-]{4,29}$/.test(project)) throw new Error('Firebase-Projektkennung ist ungültig.')
  const response = await fetch(`https://${project}.web.app/__/firebase/init.json`, { signal: AbortSignal.timeout(15_000) })
  if (!response.ok) throw new Error('Die öffentliche Firebase-Webkonfiguration ist nicht erreichbar.')
  const config = await response.json()
  const mapping = { API_KEY: 'apiKey', AUTH_DOMAIN: 'authDomain', PROJECT_ID: 'projectId', STORAGE_BUCKET: 'storageBucket', MESSAGING_SENDER_ID: 'messagingSenderId', APP_ID: 'appId' }
  if (config.projectId !== project || Object.values(mapping).some((key) => typeof config[key] !== 'string' || !config[key] || /[\r\n]/.test(config[key]))) {
    throw new Error('Die öffentliche Webkonfiguration passt nicht zum Projekt oder ist unvollständig.')
  }
  if (!checkSource) writeFileSync(destination, Object.entries(mapping).map(([key, value]) => `VITE_FIREBASE_${key}=${config[value]}`).join('\n') + '\n', { encoding: 'utf8', flag: 'wx' })
  console.log(checkSource ? 'Öffentliche Webkonfiguration vollständig und dem Projekt zugeordnet.' : 'Öffentliche Webkonfiguration übernommen; keine Zugangsdaten oder Server-Secrets erforderlich.')
}
