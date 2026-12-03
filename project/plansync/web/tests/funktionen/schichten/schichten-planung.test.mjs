import test from 'node:test'
import assert from 'node:assert/strict'
import { calculateShiftHours, dayLanes, isAdditionalShift, isValidTimeValue, schedulePeople, shiftKind } from '../../../src/schedule-utils.js'

test('validiert vollständige Uhrzeiten und weist leere Werte zurück', () => {
  assert.equal(isValidTimeValue('07:30'), true)
  assert.equal(isValidTimeValue('23:59'), true)
  assert.equal(isValidTimeValue(''), false)
  assert.equal(isValidTimeValue('24:00'), false)
})

test('rechnet Abwesenheiten mit der individuellen täglichen Arbeitszeit', () => {
  assert.equal(calculateShiftHours({ type: 'VACATION' }, 'B&O Service', 6), 6)
  assert.equal(calculateShiftHours({ type: 'SICK' }, 'DB Sicherheit', 7.5), 7.5)
})

test('zieht bei einer B&O-Schicht die tarifliche Pause ab', () => {
  const shift = { type: 'MORNING', startTimeEpoch: 0, endTimeEpoch: 8.5 * 60 * 60 }
  assert.equal(calculateShiftHours(shift, 'B&O Service'), 8)
})

test('unterscheidet Zusatzschichten von allgemeinen eigenen Texten', () => {
  const baseShift = { company: 'B&O Service', type: 'CUSTOM' }
  assert.equal(isAdditionalShift({ ...baseShift, additionalShift: true }, 'B&O Service'), true)
  assert.equal(isAdditionalShift({ ...baseShift, additionalShift: false }, 'B&O Service'), false)
  assert.equal(isAdditionalShift(baseShift, 'B&O Service'), true)
})

test('ordnet Einträge nach Art für die Farbgebung', () => {
  assert.equal(shiftKind({ type: 'MORNING' }), 'work')
  assert.equal(shiftKind({ type: 'FREE' }), 'free')
  assert.equal(shiftKind({ type: 'VACATION' }), 'vacation')
  assert.equal(shiftKind({ type: 'SICK' }), 'sick')
  assert.equal(shiftKind({ type: 'EMERGENCY' }), 'emergency')
  assert.equal(shiftKind({ type: 'LATE', emergencyDuty: true }), 'emergency')
})

test('führt die eigene Person zuerst und Partner alphabetisch', () => {
  const people = schedulePeople([
    { userId: 'z', userName: 'Zoe' },
    { userId: 'me', userName: 'Ich' },
    { userId: 'b', userName: 'Bea' },
    { userId: 'z', userName: 'Zoe' },
  ], 'me', 'Alex')
  assert.deepEqual(people.map((person) => person.name), ['Alex', 'Bea', 'Zoe'])
  assert.equal(people[0].own, true)
})

test('nimmt den aktuellen Namen aus der Mitgliederliste statt aus alten Schichten', () => {
  const people = schedulePeople(
    [{ userId: 'p', userName: 'Alter Name' }],
    'me',
    'Yves',
    [{ id: 'me', displayName: 'Yves' }, { id: 'p', uid: 'p', displayName: 'Alex' }, { id: 'q', displayName: 'Bea' }],
  )
  assert.deepEqual(people.map((person) => [person.id, person.name]), [['me', 'Yves'], ['p', 'Alex'], ['q', 'Bea']])
})

test('hält jede Person in ihrer Spur und zählt weitere Einträge', () => {
  const people = [{ id: 'me', own: true }, { id: 'p', own: false }]
  assert.deepEqual(dayLanes([], people), { lanes: [], hidden: 0 })

  const partnerOnly = dayLanes([{ userId: 'p', type: 'FREE' }], people)
  assert.equal(partnerOnly.lanes[0].shift, null)
  assert.equal(partnerOnly.lanes[1].shift.type, 'FREE')
  assert.equal(partnerOnly.hidden, 0)

  const twoOwn = dayLanes([
    { userId: 'me', type: 'LATE', startTimeEpoch: 200 },
    { userId: 'me', type: 'MORNING', startTimeEpoch: 100 },
    { userId: 'p', type: 'SICK', startTimeEpoch: 0 },
  ], people)
  assert.equal(twoOwn.lanes[0].shift.type, 'MORNING')
  assert.equal(twoOwn.hidden, 1)

  const capped = dayLanes([{ userId: 'p', type: 'FREE' }], people, 1)
  assert.equal(capped.lanes.length, 1)
  assert.equal(capped.hidden, 1)
})
