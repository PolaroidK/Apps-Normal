import assert from 'node:assert/strict'

/** Synthetische Einzelkonten für App, Uhr und Browser. */
export async function seedClientAccounts(auth, db) {
  for (const [uid, email, name, wear] of [
    ['app-testkonto', 'app-test@example.invalid', 'Appprobe', false],
    ['watch-testkonto', 'watch-test@example.invalid', 'Watchprobe', true],
    ['browser-testkonto', 'browser-test@example.invalid', 'Browserprobe', false],
  ]) {
    await auth.createUser({ uid, email, password: 'SynthetischerTest-2026!' })
    if (wear) await auth.setCustomUserClaims(uid, { wear: true, groupId: uid })
    await db.collection('users').doc(uid).set({ uid, name, email, company: 'DB Sicherheit', syncGroupId: uid,
      weeklyHours: 40, workingDaysPerWeek: 5, vacationDaysAnnual: 30, role: 'employee', status: 'active', themeColor: 'cyan' })
    await db.doc(`groups/${uid}`).set({ createdBy: uid })
    await db.doc(`groups/${uid}/members/${uid}`).set({ name })
  }
}

/** Gemeinsame synthetische Konten für die echten Android-Kopplungsabläufe. */
export async function seedPartnerLinks(auth, db) {
  assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8080')
  assert.equal(process.env.FIREBASE_AUTH_EMULATOR_HOST, '127.0.0.1:9099')
  for (const scenario of ['repeat', 'unlinked', 'separate', 'stale', 'replaced', 'offline', 'first']) {
    const owner = 'link-' + scenario + '-owner'
    const guest = 'link-' + scenario + '-guest'
    for (const [uid, name] of [[owner, 'Testperson A'], [guest, 'Testperson B']]) {
      await auth.createUser({ uid, email: uid + '@example.invalid', password: 'SynthetischerTest-2026!' })
      const syncGroupId = scenario === 'unlinked' ? null : ['separate', 'first'].includes(scenario) ? uid : owner
      await db.doc('users/' + uid).set({ uid, name, company: 'Testbetrieb', syncGroupId })
    }
    if (scenario === 'first') continue
    const writer = db.bulkWriter()
    const groups = scenario === 'separate' ? [[owner, [owner]], [guest, [guest]]] : [[owner, [owner, guest]]]
    if (['repeat', 'unlinked'].includes(scenario)) groups.push([guest, [owner, guest]]) // frühere leere Fehlkopplung
    for (const [groupId, members] of groups) {
      writer.set(db.doc('groups/' + groupId), { uid: groupId, createdBy: owner, createdAt: 12345, status: 'active' })
      for (const uid of members) {
        writer.set(db.doc('groups/' + groupId + '/members/' + uid), { uid, joinedAt: 12345, syncGroupId: groupId, displayName: uid, company: 'Testbetrieb' })
        if (['repeat', 'unlinked'].includes(scenario) && groupId === guest) continue
        for (let day = new Date('2026-01-01T12:00:00Z'); day <= new Date('2026-11-30T12:00:00Z'); day.setUTCDate(day.getUTCDate() + 1)) {
          const key = day.toISOString().slice(0, 10)
          writer.set(db.doc('groups/' + groupId + '/members/' + uid + '/schedule/' + key), {
            id: uid + '-' + key, userId: uid, userName: uid, syncGroupId: groupId,
            company: 'Testbetrieb', type: 'MORNING', startTimeEpoch: day.getTime() / 1000,
            endTimeEpoch: day.getTime() / 1000 + 3600, note: 'Synthetischer Dienstplan',
          })
        }
      }
    }
    await writer.close()
    console.log('Synthetischer Kopplungsfall vorbereitet: ' + scenario)
  }
}
