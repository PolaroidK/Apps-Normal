import test from 'node:test'
import assert from 'node:assert/strict'
import { subscribeSchedule } from '../../../src/data/scheduleSubscription.js'

function fixture() {
  const callbacks = { profiles: [], groups: [], schedules: [] }
  const add = (kind, values) => { const item = { ...values, stopped: false }; callbacks[kind].push(item); return () => { item.stopped = true } }
  const source = {
    profile: (uid, next, error) => add('profiles', { uid, next, error }),
    members: (groupId, next, error) => add('groups', { groupId, next, error }),
    schedule: (groupId, uid, next, error) => add('schedules', { groupId, uid, next, error }),
  }
  const states = []
  const stop = subscribeSchedule(source, 'ich', (state) => states.push(state))
  return { callbacks, states, stop, latest: () => states.at(-1) }
}

test('späte Antworten einer abgemeldeten Sitzung ändern keine Daten', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({ syncGroupId: 'alt' })
  f.stop()
  const count = f.states.length
  f.callbacks.profiles[0].next({ syncGroupId: 'fremd' })
  f.callbacks.groups[0].next([{ id: 'partner' }])
  f.callbacks.schedules[0].next([{ id: 'veraltet' }], false)
  assert.equal(f.states.length, count)
  assert.ok(Object.values(f.callbacks).flat().every((item) => item.stopped))
})

test('Gruppenwechsel verwirft alte Pläne und verspätete Fehler', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({ syncGroupId: 'alt' })
  f.callbacks.schedules[0].next([{ id: 'alter-plan' }], false)
  f.callbacks.profiles[0].next({ syncGroupId: 'neu' })
  f.callbacks.schedules[0].next([{ id: 'alter-plan' }], false)
  f.callbacks.schedules[0].error()
  f.callbacks.groups[0].error()
  assert.equal(f.latest().groupId, 'neu')
  assert.deepEqual(f.latest().shifts, [])
  assert.equal(f.latest().liveState, 'loading')
})

test('entfernte Partner und deren späte Antworten bleiben ausgeblendet', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({ syncGroupId: 'gruppe' })
  f.callbacks.groups[0].next([{ id: 'partner' }])
  const partner = f.callbacks.schedules.find((item) => item.uid === 'partner')
  partner.next([{ id: 'privat', startTimeEpoch: 1 }], false)
  assert.equal(f.latest().shifts.length, 1)
  f.callbacks.groups[0].next([])
  partner.next([{ id: 'privat', startTimeEpoch: 1 }], false)
  assert.deepEqual(f.latest().shifts, [])
  assert.equal(partner.stopped, true)
})

test('ein Gruppenfehler entfernt Partnerdaten und benennt den Fehler', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({ syncGroupId: 'gruppe' })
  f.callbacks.groups[0].next([{ id: 'partner' }])
  f.callbacks.schedules.find((item) => item.uid === 'partner').next([{ id: 'privat' }], false)
  f.callbacks.groups[0].error()
  assert.deepEqual(f.latest().shifts, [])
  assert.deepEqual(f.latest().members, [])
  assert.equal(f.latest().liveState, 'error')
})

test('neues Einzelkonto ohne Mitgliedseintrag meldet keinen Verbindungsfehler', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({})
  f.callbacks.schedules[0].next([{ id: 'eigen', startTimeEpoch: 1 }], false)
  f.callbacks.groups[0].error({ code: 'permission-denied' })
  assert.equal(f.latest().syncError, '')
  assert.equal(f.latest().liveState, 'live')
  assert.equal(f.latest().shifts.length, 1)
})

test('fehlende Mitglieder einer echten Gruppe bleiben ein Fehler', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({ syncGroupId: 'gruppe' })
  f.callbacks.groups[0].error({ code: 'permission-denied' })
  assert.match(f.latest().syncError, /Gruppenmitglieder/)
})

test('angenommene Anfrage abonniert die eigene Gruppe neu und zeigt den Partner', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({})
  f.callbacks.groups[0].error({ code: 'permission-denied' })
  f.callbacks.profiles[0].next({ syncGroupId: 'ich' })
  assert.equal(f.callbacks.groups.length, 2)
  f.callbacks.groups[1].next([{ id: 'ich' }, { id: 'partner' }])
  const partner = f.callbacks.schedules.find((item) => item.uid === 'partner' && item.groupId === 'ich')
  partner.next([{ id: 'p', startTimeEpoch: 2 }], false)
  assert.equal(f.latest().shifts.length, 1)
  assert.equal(f.latest().groupId, 'ich')
})

test('ein späterer Erfolg hebt nur den eigenen Fehler auf', () => {
  const f = fixture()
  f.callbacks.profiles[0].next({ syncGroupId: 'gruppe' })
  f.callbacks.groups[0].next([{ id: 'partner' }])
  const partner = f.callbacks.schedules.find((item) => item.uid === 'partner')
  partner.error()
  f.callbacks.schedules[0].next([], false)
  assert.match(f.latest().syncError, /Dienstplan/)
  partner.next([], false)
  assert.equal(f.latest().syncError, '')
})
