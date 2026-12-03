// Abnahme (Stufe 4): Browser und Uhr gegen die lokalen Firebase-Emulatoren (npm run test:acceptance).
// Der Browserlauf braucht Playwright aus project/plansync/web; der Uhrlauf läuft nur mit einem ausdrücklich
// benannten Uhr-Emulator (PLANSYNC_WEAR_SERIAL=emulator-5584) und den gebauten Debug-APKs der Uhr.
import { test, before, after } from 'node:test'
import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { createRequire } from 'node:module'
import { mkdirSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { join } from 'node:path'
import { seedClientAccounts } from '../hilfen/partner-link-fixtures.mjs'
import { describeInstrumentationFailures } from '../hilfen/instrument-output.mjs'

const root = fileURLToPath(new URL('../../../../../../', import.meta.url))
const logs = join(root, 'build/plansync/abnahme')
const require = createRequire(new URL('../../../functions/package.json', import.meta.url))
const { initializeApp, deleteApp } = require('firebase-admin/app')
const { getAuth } = require('firebase-admin/auth')
const { getFirestore } = require('firebase-admin/firestore')
let app

before(async () => {
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080')
  assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099')
  mkdirSync(logs, { recursive: true })
  app = initializeApp({ projectId: 'demo-plansync-rules-test' })
  await seedClientAccounts(getAuth(), getFirestore())
})

after(async () => {
  await getFirestore().terminate()
  await deleteApp(app)
})

test('Web-Partneranfrage bewahrt Quellgruppe, vorhandenen Dienstplan und eindeutige Anfragekennung', async () => {
  await getFirestore().doc('sync_codes/WEB123').set({ uid: 'browser-partner-testkonto', displayName: 'Partnerprobe', company: 'Testbetrieb' })
  await getFirestore().doc('groups/browser-testkonto/members/browser-testkonto/schedule/2026-01-01').set({
    id: 'browser-januar', userId: 'browser-testkonto', userName: 'Browserprobe', company: 'DB Sicherheit',
    syncGroupId: 'browser-testkonto', type: 'MORNING', startTimeEpoch: 1767268800, endTimeEpoch: 1767297600,
  })
  const output = execFileSync(process.execPath, [join(root, 'project/plansync/web/tests/hilfen/firebase-browser.mjs')], {
    encoding: 'utf8', timeout: 180000, maxBuffer: 4 * 1024 * 1024,
  })
  writeFileSync(join(logs, 'web-browser.log'), output)
  const request = (await getFirestore().doc('sync_requests/browser-partner-testkonto').get()).data()
  assert.equal(request.fromUid, 'browser-testkonto')
  assert.equal(request.fromGroupId, 'browser-testkonto')
  assert.equal(request.fromHasSchedules, true)
  assert.match(request.requestId, /^[a-f0-9-]{36}$/)
  assert.equal((await getFirestore().doc('users/browser-testkonto').get()).get('syncGroupId'), 'browser-testkonto')
})

test('Uhr-Gerätetests laufen auf dem isolierten Wear-OS-Emulator', { skip: !process.env.PLANSYNC_WEAR_SERIAL && 'kein Uhr-Emulator benannt (PLANSYNC_WEAR_SERIAL)' }, () => {
  const serial = process.env.PLANSYNC_WEAR_SERIAL
  assert.match(serial, /^emulator-\d+$/)
  const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT
  assert.ok(sdk, 'Android SDK fehlt.')
  const adb = join(sdk, 'platform-tools', process.platform === 'win32' ? 'adb.exe' : 'adb')
  const avd = execFileSync(adb, ['-s', serial, 'emu', 'avd', 'name'], { encoding: 'utf8' }).replaceAll('\r', '').split('\n')[0]
  assert.equal(avd, 'Galaxy_Watch')
  for (const file of ['build/plansync/wear/outputs/apk/debug/wear-debug.apk', 'build/plansync/wear/outputs/apk/androidTest/debug/wear-debug-androidTest.apk']) {
    assert.match(execFileSync(adb, ['-s', serial, 'install', '-r', '-t', '-g', join(root, file)], { encoding: 'utf8' }), /Success/)
  }
  const output = execFileSync(adb, ['-s', serial, 'shell', 'am', 'instrument', '-w', '-r', 'de.solvex.plansync.test/androidx.test.runner.AndroidJUnitRunner'], { encoding: 'utf8', timeout: 180000 })
  writeFileSync(join(logs, 'wear-instrumentation.log'), output)
  const failures = describeInstrumentationFailures(output)
  assert.ok(!failures && /OK \(\d+ tests?\)/.test(output), `Wear-Prüfung fehlgeschlagen:\n${failures || output.slice(-4000)}`)
  assert.doesNotMatch(output, /FAILURES|INSTRUMENTATION_FAILED|Process crashed/)
})
