import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import { seedClientAccounts, seedPartnerLinks } from './partner-link-fixtures.mjs'

// Vorbereitungshaken des Gerätetest-Bausteins (project/tools/run_device_tests.py):
// legt die synthetischen Konten der App-Gerätetests in den laufenden Emulatoren an.
const project = process.env.GCLOUD_PROJECT
assert.match(project ?? '', /^demo-/, 'Nur gegen ein Demo-Projekt der lokalen Emulatoren.')
const require = createRequire(new URL('../../../functions/package.json', import.meta.url))
const { initializeApp, deleteApp } = require('firebase-admin/app')
const { getAuth } = require('firebase-admin/auth')
const { getFirestore } = require('firebase-admin/firestore')
const app = initializeApp({ projectId: project })
try {
  await seedClientAccounts(getAuth(), getFirestore())
  await seedPartnerLinks(getAuth(), getFirestore())
  console.log('Testdaten der Gerätetests in ' + project + ' angelegt.')
} finally {
  await getFirestore().terminate()
  await deleteApp(app)
}
