import { access, readFile, writeFile } from 'node:fs/promises';

const destination = new URL('../.env.local', import.meta.url);
try {
  await access(destination);
  throw new Error('.env.local ist bereits vorhanden und wird nicht überschrieben.');
} catch (error) {
  if (error.code !== 'ENOENT') throw error;
}
const android = JSON.parse(await readFile(new URL('../../app/google-services.json', import.meta.url), 'utf8'));
const response = await fetch('https://solvex-store.web.app/__/firebase/init.json', { signal: AbortSignal.timeout(15000) });
if (!response.ok) throw new Error(`Firebase-Webkonfiguration nicht abrufbar: ${response.status}`);
const config = await response.json();
if (config.projectId !== android.project_info.project_id) throw new Error('Web- und Android-Projekt stimmen nicht überein.');
const fields = {
  VITE_FIREBASE_API_KEY: 'apiKey',
  VITE_FIREBASE_AUTH_DOMAIN: 'authDomain',
  VITE_FIREBASE_PROJECT_ID: 'projectId',
  VITE_FIREBASE_STORAGE_BUCKET: 'storageBucket',
  VITE_FIREBASE_MESSAGING_SENDER_ID: 'messagingSenderId',
  VITE_FIREBASE_APP_ID: 'appId',
  VITE_FIREBASE_MEASUREMENT_ID: 'measurementId',
};
const lines = Object.entries(fields).map(([name, field]) => {
  if (typeof config[field] !== 'string' || !config[field]) throw new Error(`Firebase-Wert fehlt: ${field}`);
  return `${name}=${JSON.stringify(config[field])}`;
});
await writeFile(destination, lines.join('\n') + '\n', { encoding: 'utf8', flag: 'wx' });
console.log('Öffentliche Firebase-Clientkonfiguration nach .env.local übernommen. Keine Werte ausgegeben.');
