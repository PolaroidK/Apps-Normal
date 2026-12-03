import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import { fileURLToPath } from 'node:url'
import { chromium } from '@playwright/test'

assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080')
assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099')
const cwd = fileURLToPath(new URL('../../', import.meta.url))
const server = spawn(process.execPath, ['node_modules/vite/bin/vite.js', '--host', '127.0.0.1', '--port', '5179', '--strictPort'], {
  cwd, windowsHide: true, stdio: 'pipe',
  env: { ...process.env, VITE_USE_FIREBASE_EMULATORS: 'true', VITE_FIREBASE_PROJECT_ID: 'demo-plansync-rules-test',
    VITE_FIREBASE_API_KEY: 'synthetic-emulator-key', VITE_FIREBASE_AUTH_DOMAIN: 'localhost',
    VITE_FIREBASE_STORAGE_BUCKET: 'demo-plansync-rules-test.invalid', VITE_FIREBASE_MESSAGING_SENDER_ID: '123',
    VITE_FIREBASE_APP_ID: '1:123:web:abcdef', VITE_FIREBASE_MEASUREMENT_ID: 'G-SYNTHETIC' },
})
let browser
try {
  let ready = false
  for (let count = 0; count < 100; count++) {
    if (server.exitCode !== null) throw new Error('Vite-Testserver wurde beendet.')
    try { if ((await fetch('http://127.0.0.1:5179')).ok) { ready = true; break } } catch { /* noch nicht bereit */ }
    await new Promise(resolve => setTimeout(resolve, 100))
  }
  assert.ok(ready)
  browser = await chromium.launch({ headless: true })
  const context = await browser.newContext({ timezoneId: 'Europe/Berlin' })
  const errors = [], backendRequests = []
  await context.route('**/*', route => {
    const url = new URL(route.request().url())
    if (['127.0.0.1', 'localhost'].includes(url.hostname) || ['data:', 'blob:'].includes(url.protocol)) return route.continue()
    if (['identitytoolkit.googleapis.com', 'securetoken.googleapis.com', 'firestore.googleapis.com'].includes(url.hostname)
      || /\.(firebaseio\.com|firebaseapp\.com|cloudfunctions\.net)$/.test(url.hostname)) backendRequests.push(url.origin)
    return route.abort()
  })
  const page = await context.newPage()
  page.on('pageerror', error => errors.push(error.message))
  await page.goto('http://127.0.0.1:5179')
  await page.getByLabel('E-Mail-Adresse').fill('browser-test@example.invalid')
  await page.getByLabel('Passwort', { exact: true }).fill('FalschesTestpasswort!')
  await page.locator('form button[type="submit"]').click()
  await page.getByRole('alert').waitFor()
  await page.getByLabel('Passwort', { exact: true }).fill('SynthetischerTest-2026!')
  await page.locator('form button[type="submit"]').click()
  await page.getByRole('button', { name: 'Profil und Einstellungen für Browserprobe öffnen' }).waitFor()
  const today = await page.evaluate(() => new Date().toLocaleDateString('de-DE', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }))
  await page.getByRole('gridcell', { name: new RegExp(today) }).click()
  await page.getByRole('button', { name: /^Eigene Schicht/ }).click()
  await page.getByLabel('Bezeichnung im Dienstplan').fill('Browserprobe Schicht')
  await page.getByLabel('Start', { exact: true }).fill('07:00')
  await page.getByLabel('Ende', { exact: true }).fill('15:00')
  await page.getByRole('button', { name: 'Speichern', exact: true }).click()
  // Die Schicht erscheint sofort aus dem lokalen Zwischenstand; neu geladen
  // wird erst nach der Bestätigung durch Firestore.
  await page.getByRole('status').filter({ hasText: 'Gespeichert.' }).waitFor()
  let shift = page.getByRole('button', { name: /^Browserprobe: Browserprobe Schicht, .*Bearbeiten$/ })
  await shift.waitFor()
  await page.reload()
  await shift.waitFor()
  await shift.click()
  await page.getByLabel('Bezeichnung im Dienstplan').fill('Browserprobe geändert')
  await page.getByRole('button', { name: 'Änderungen speichern', exact: true }).click()
  await page.getByRole('dialog', { name: /^Schicht (planen|bearbeiten)$/ }).waitFor({ state: 'hidden' })
  shift = page.getByRole('button', { name: /^Browserprobe: Browserprobe geändert, .*Bearbeiten$/ })
  await shift.waitFor()
  for (const name of ['Monatsnachweis', 'Jahresarbeitszeit']) {
    await page.getByRole('button', { name: 'PDF exportieren', exact: true }).click()
    const download = page.waitForEvent('download')
    await page.getByRole('button', { name: new RegExp(name) }).click()
    const file = await download
    const chunks = []
    for await (const chunk of await file.createReadStream()) chunks.push(chunk)
    const content = Buffer.concat(chunks)
    assert.ok(content.length > 1000 && content.subarray(0, 5).toString() === '%PDF-')
    assert.ok(content.toString('latin1').includes('%%EOF'))
    const close = page.getByRole('button', { name: 'PDF-Export schließen' })
    if (await close.isVisible()) await close.click()
  }
  await shift.click()
  page.on('dialog', dialog => dialog.accept())
  await page.getByRole('button', { name: 'Schicht löschen', exact: true }).click()
  await shift.waitFor({ state: 'detached' })
  await page.getByRole('status').filter({ hasText: 'Schicht gelöscht.' }).waitFor()
  await page.reload()
  await page.getByRole('button', { name: 'Profil und Einstellungen für Browserprobe öffnen' }).waitFor()
  assert.equal(await shift.count(), 0)
  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByRole('button', { name: 'Profil und Einstellungen für Browserprobe öffnen' }).click()
  await page.getByRole('button', { name: /Sync & Geräte/ }).click()
  await page.getByPlaceholder('Code eingeben').fill('WEB123')
  await page.getByRole('button', { name: 'Anfragen', exact: true }).click()
  await page.getByText('Anfrage an Partnerprobe gesendet.', { exact: true }).waitFor()
  await page.getByRole('button', { name: 'Profil und Einstellungen für Browserprobe öffnen' }).click()
  await page.getByRole('button', { name: 'Abmelden', exact: true }).click()
  await page.getByLabel('E-Mail-Adresse').waitFor()
  assert.deepEqual(errors, [])
  assert.deepEqual(backendRequests, [])
  console.log(JSON.stringify({ login: true, wrongPasswordRejected: true, createEditDeleteAndReload: true, monthAndYearPdf: true, mobileProfileAndLogout: true, partnerRequest: true, firebase13: true, pageErrors: errors, externalBackendRequests: backendRequests }))
} finally {
  await browser?.close()
  server.kill()
}
