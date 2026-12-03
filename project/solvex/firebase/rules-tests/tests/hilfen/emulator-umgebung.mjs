// Gemeinsame Umgebung der Solvex-Abnahme gegen die lokalen Firebase-Emulatoren (npm run test:acceptance):
// prüft die Emulatoradressen, setzt das Demo-Projekt und entfernt jeden Zugang zu echten Projekten.
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';

export const projectId = 'demo-solvex-rules-test';

export function setzeEmulatorUmgebung() {
  for (const [key, expected] of Object.entries({ FIRESTORE_EMULATOR_HOST: '127.0.0.1:8080', FIREBASE_AUTH_EMULATOR_HOST: '127.0.0.1:9099', FIREBASE_STORAGE_EMULATOR_HOST: '127.0.0.1:9199' })) {
    assert.equal(process.env[key], expected, key);
  }
  Object.assign(process.env, { SOLVEX_INTEGRATION_TESTS: 'local', GCLOUD_PROJECT: projectId, FIREBASE_CONFIG: JSON.stringify({ projectId, storageBucket: `${projectId}.appspot.com` }), SOLVEX_SMTP_PASSWORD: '' });
  delete process.env.GOOGLE_APPLICATION_CREDENTIALS;
  delete process.env.FIREBASE_TOKEN;
}

export const starte = (command, args, cwd) => new Promise((resolve, reject) => {
  const child = spawn(command, args, { cwd, stdio: 'inherit', env: process.env, windowsHide: true });
  child.on('error', reject);
  child.on('exit', code => code === 0 ? resolve() : reject(new Error(`${command} ${args.join(' ')} endete mit ${code}`)));
});
