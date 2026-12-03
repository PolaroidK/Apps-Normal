import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import { after, before, test } from 'node:test'

// Ausschließlich lokale Demo-Emulatoren, niemals ADC oder echte Konten verwenden.
assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080')
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099')
const projectId = 'demo-plansync-rules-test'
process.env.GCLOUD_PROJECT = projectId
process.env.FIREBASE_CONFIG = JSON.stringify({ projectId })
const require = createRequire(new URL('../../../../functions/package.json', import.meta.url))
const functions = require('./index.js')
const { getAuth } = require('firebase-admin/auth')
const { getFirestore } = require('firebase-admin/firestore')
const express = require('express')
const app = express()
app.use(express.json())
app.all('/create', functions.createWearPairingCode)
app.all('/redeem', functions.redeemWearPairingCode)
let server, base, idToken
const uid = 'sdk-integration-testkonto'

async function call(path, body, token = null) {
  return fetch(base + path, {
    method: 'POST', headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: JSON.stringify(body),
  })
}

before(async () => {
  server = app.listen(0, '127.0.0.1')
  await new Promise(resolve => server.once('listening', resolve))
  base = `http://127.0.0.1:${server.address().port}`
  await getAuth().createUser({ uid, email: 'sdk-test@example.invalid', password: 'SynthetischerTest-2026!' })
  await getFirestore().collection('users').doc(uid).set({ name: 'Testkonto', syncGroupId: uid, company: 'Testbetrieb' })
  const login = await fetch('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=synthetic', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'sdk-test@example.invalid', password: 'SynthetischerTest-2026!', returnSecureToken: true }),
  })
  assert.equal(login.status, 200)
  idToken = (await login.json()).idToken
})

after(async () => {
  if (server) await new Promise(resolve => server.close(resolve))
  await getFirestore().terminate()
})

test('aktualisiertes Admin-SDK prüft echte Emulator-ID-Tokens und erstellt einmalige Wear-Codes', async () => {
  assert.equal((await call('/create', {})).status, 401)
  const created = await call('/create', {}, idToken)
  assert.equal(created.status, 200)
  const { code } = await created.json()
  assert.match(code, /^\d{6}$/)
  const redeemed = await call('/redeem', { code })
  assert.equal(redeemed.status, 200)
  const session = await redeemed.json()
  assert.equal(session.uid, uid)
  const login = await fetch('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signInWithCustomToken?key=synthetic', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ token: session.customToken, returnSecureToken: true }),
  })
  assert.equal(login.status, 200)
  const decoded = await getAuth().verifyIdToken((await login.json()).idToken)
  assert.equal(decoded.uid, uid)
  assert.equal(decoded.wear, true)
  assert.equal(decoded.groupId, uid)
  const profile = await getFirestore().collection('users').doc(uid).get()
  assert.equal(profile.get('wearLinked'), true)
  assert.ok(profile.get('wearLinkedAt').toMillis() > 0)
  assert.equal((await call('/redeem', { code })).status, 404)
})

test('HTTP-Methoden und erlaubte Browserherkunft bleiben erhalten', async () => {
  assert.equal((await fetch(base + '/create')).status, 405)
  const preflight = await fetch(base + '/create', { method: 'OPTIONS', headers: { Origin: 'http://localhost:5173' } })
  assert.equal(preflight.status, 204)
  assert.equal(preflight.headers.get('access-control-allow-origin'), 'http://localhost:5173')
})
