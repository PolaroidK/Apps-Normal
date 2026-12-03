import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { after, before, test } from 'node:test'
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import { collection, collectionGroup, doc, getDoc, getDocs, query, runTransaction, setDoc, where, writeBatch } from 'firebase/firestore'

const owner = 'rules-link-owner'
const guest = 'rules-link-guest'
let environment

before(async () => {
  environment = await initializeTestEnvironment({
    projectId: 'demo-plansync-rules-test',
    firestore: { host: '127.0.0.1', port: 8080, rules: readFileSync(new URL('../../../../firestore.rules', import.meta.url), 'utf8') },
  })
  await environment.withSecurityRulesDisabled(async context => {
    const db = context.firestore()
    await setDoc(doc(db, 'groups', owner), { createdAt: 12345, createdBy: owner })
    for (const uid of [owner, guest]) {
      await setDoc(doc(db, 'users', uid), { syncGroupId: owner, company: 'Testbetrieb' })
      await setDoc(doc(db, 'groups', owner, 'members', uid), { uid, joinedAt: 12345, company: 'Testbetrieb' })
      for (const date of ['2026-01-01', '2026-11-30']) {
        await setDoc(doc(db, 'groups', owner, 'members', uid, 'schedule', date), {
          id: uid + '-' + date, userId: uid, syncGroupId: owner, startTimeEpoch: 1,
        })
      }
    }
  })
})

after(async () => { await environment?.cleanup() })

test('wiederholte Kopplung in beiden Richtungen benötigt keine fremden Mitgliedsschreibrechte', async () => {
  for (const [recipient, sender] of [[guest, owner], [owner, guest]]) {
    const db = environment.authenticatedContext(recipient).firestore()
    const senderDb = environment.authenticatedContext(sender).firestore()
    const inbox = doc(db, 'sync_requests', recipient)
    await assertSucceeds(setDoc(doc(senderDb, 'sync_requests', recipient), {
      fromUid: sender, toUid: recipient, status: 'pending', fromGroupId: owner, fromHasSchedules: true,
    }))
    const partnerBefore = (await getDoc(doc(db, 'groups', owner, 'members', sender))).data()
    // Der Vertrag der Android-Transaktion: nur eigenes Profil/Mitglied und Anfrage schreiben.
    await assertSucceeds(runTransaction(db, async transaction => {
      await transaction.get(inbox)
      await transaction.get(doc(db, 'users', recipient))
      await transaction.get(doc(db, 'groups', owner, 'members', recipient))
      await transaction.get(doc(db, 'groups', owner, 'members', sender))
      transaction.set(doc(db, 'groups', owner, 'members', recipient), { syncGroupId: owner }, { merge: true })
      transaction.update(doc(db, 'users', recipient), { syncGroupId: owner })
      transaction.update(inbox, { status: 'accepted', groupId: owner })
    }))
    assert.deepEqual((await getDoc(doc(db, 'groups', owner, 'members', sender))).data(), partnerBefore)
    await assertSucceeds(runTransaction(senderDb, async transaction => {
      const request = doc(senderDb, 'sync_requests', recipient)
      await transaction.get(request)
      await transaction.get(doc(senderDb, 'users', sender))
      transaction.update(doc(senderDb, 'users', sender), { syncGroupId: owner })
      transaction.delete(request)
    }))
    for (const uid of [owner, guest]) {
      const schedule = await assertSucceeds(getDocs(collection(senderDb, 'groups', owner, 'members', uid, 'schedule')))
      assert.deepEqual(schedule.docs.map(document => document.id), ['2026-01-01', '2026-11-30'])
    }
    const wearDb = environment.authenticatedContext(sender, { wear: true }).firestore()
    const watchPlan = await assertSucceeds(getDocs(query(collectionGroup(wearDb, 'schedule'), where('syncGroupId', '==', owner))))
    assert.equal(watchPlan.size, 4)
  }
  assert.equal((await getDoc(doc(environment.authenticatedContext(owner).firestore(), 'groups', owner))).data().createdAt, 12345)
})

test('alte Wiederholung mit fremdem Mitgliedsschreibzugriff wird weiterhin vollständig abgelehnt', async () => {
  const db = environment.authenticatedContext(guest).firestore()
  const batch = writeBatch(db)
  batch.set(doc(db, 'groups', owner, 'members', owner), { joinedAt: 99999 }, { merge: true })
  batch.update(doc(db, 'users', guest), { syncGroupId: guest })
  await assertFails(batch.commit())
  assert.equal((await getDoc(doc(db, 'users', guest))).data().syncGroupId, owner)
})

test('Fremdkonten und Uhr-Sitzungen erhalten durch die Kopplung keine neuen Schreibrechte', async () => {
  for (const db of [
    environment.authenticatedContext('rules-link-stranger').firestore(),
    environment.authenticatedContext(guest, { wear: true }).firestore(),
  ]) {
    await assertFails(setDoc(doc(db, 'groups', owner, 'members', owner), { joinedAt: 99999 }, { merge: true }))
    await assertFails(setDoc(doc(db, 'sync_requests', owner), { fromUid: guest, status: 'accepted', groupId: owner }))
  }
})
