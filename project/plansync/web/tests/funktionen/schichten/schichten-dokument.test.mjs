import test from 'node:test'
import assert from 'node:assert/strict'

// Die Epochenwerte unten stammen aus Dokumenten, die die bisherige Web-App im
// Firebase-Emulator gespeichert hat. Sie gelten für deutsche Ortszeit.
process.env.TZ = 'Europe/Berlin'
const { buildShiftRecord, dateKeysInRange, newShiftDocumentId, shiftInputError, shiftsReplacedBy } = await import('../../../src/schedule-utils.js')

const FIELDS = ['additionalShift', 'breakManual', 'breakMinutes', 'company', 'customLabel', 'emergencyDuty', 'endTimeEpoch', 'homeOffice', 'id', 'note',
  'notificationBatchId', 'startTimeEpoch', 'syncGroupId', 'type', 'userId', 'userName']

const base = { breakManual: false, breakMinutes: '0', customLabel: '', displayName: 'Alex', emergencyDuty: false, groupId: 'g', homeOffice: false, id: 'i', note: '', notificationBatchId: 'n', uid: 'u' }

test('Schichtdokument behält genau die vertraglichen Felder', () => {
  const record = buildShiftRecord({ ...base, company: 'DB Sicherheit', dateKey: '2026-11-02', startTime: '06:00', endTime: '14:00', optionId: 'MORNING', type: 'MORNING' })
  assert.deepEqual(Object.keys(record).sort(), FIELDS)
  assert.deepEqual(record, {
    id: 'i', userId: 'u', userName: 'Alex', company: 'DB Sicherheit', syncGroupId: 'g', type: 'MORNING', customLabel: '',
    breakMinutes: null, breakManual: null, additionalShift: false, startTimeEpoch: 1793595600, endTimeEpoch: 1793624400,
    note: '', emergencyDuty: false, homeOffice: false, notificationBatchId: 'n',
  })
})

test('Nachtschicht endet am Folgetag, Tagesstatus nie', () => {
  const night = buildShiftRecord({ ...base, company: 'DB Sicherheit', dateKey: '2026-11-08', startTime: '20:30', endTime: '06:30', optionId: 'NIGHT', type: 'NIGHT' })
  assert.equal(night.startTimeEpoch, 1794166200)
  assert.equal(night.endTimeEpoch, 1794202200)
  // Abwesenheiten sind ganztägig wie in der Android-App (ShiftDefaults: 00:00–00:00),
  // unabhängig von den Zeitfeldern; Homeoffice wird dabei nie gesetzt.
  const vacation = buildShiftRecord({ ...base, company: 'DB Sicherheit', homeOffice: true, dateKey: '2026-11-15', startTime: '08:00', endTime: '16:00', optionId: 'VACATION', type: 'VACATION' })
  assert.equal(vacation.startTimeEpoch, 1794697200)
  assert.equal(vacation.endTimeEpoch, vacation.startTimeEpoch)
  assert.equal(vacation.homeOffice, false)
  const free = buildShiftRecord({ ...base, company: 'DB Sicherheit', dateKey: '2026-11-15', startTime: '00:00', endTime: '00:00', optionId: 'FREE', type: 'FREE' })
  assert.equal(free.endTimeEpoch, free.startTimeEpoch)
})

test('B&O: Pause, Zusatzschicht und Notdienst wie bisher belegt', () => {
  const middle = buildShiftRecord({ ...base, company: 'B&O Service', breakMinutes: '30', dateKey: '2026-11-05', startTime: '09:30', endTime: '18:00', optionId: 'MIDDLE', type: 'MIDDLE' })
  assert.equal(middle.breakMinutes, 30)
  assert.equal(middle.breakManual, false)
  const extra = buildShiftRecord({ ...base, company: 'B&O Service', customLabel: ' Zusatz ', dateKey: '2026-11-06', startTime: '18:00', endTime: '22:00', optionId: 'ADDITIONAL', type: 'CUSTOM' })
  assert.equal(extra.additionalShift, true)
  assert.equal(extra.customLabel, 'Zusatz')
  const emergency = buildShiftRecord({ ...base, company: 'B&O Service', dateKey: '2026-11-07', startTime: '08:00', endTime: '20:00', optionId: 'EMERGENCY', type: 'EMERGENCY' })
  assert.equal(emergency.emergencyDuty, true)
  const dbEmergencyFlag = buildShiftRecord({ ...base, company: 'DB Sicherheit', emergencyDuty: true, dateKey: '2026-11-07', startTime: '08:00', endTime: '16:00', optionId: 'DISPO', type: 'DISPO' })
  assert.equal(dbEmergencyFlag.emergencyDuty, false)
})

test('freie Firmen behalten ihre Bezeichnung, DB nur bei eigenem Text', () => {
  assert.equal(buildShiftRecord({ ...base, company: 'Musterteam', customLabel: 'Werkstatt', dateKey: '2026-11-02', startTime: '08:00', endTime: '16:00', optionId: 'SCHOOL', type: 'SCHOOL' }).customLabel, 'Werkstatt')
  assert.equal(buildShiftRecord({ ...base, company: 'DB Sicherheit', customLabel: 'Rest', dateKey: '2026-11-02', startTime: '06:00', endTime: '14:00', optionId: 'MORNING', type: 'MORNING' }).customLabel, '')
})

test('Dokument-ID: ein Eintrag je Tag, eigene Texte zusätzlich', () => {
  assert.equal(newShiftDocumentId('2026-11-02', 'MORNING', 'x'), '2026-11-02')
  assert.equal(newShiftDocumentId('2026-11-02', 'CUSTOM', 'x'), '2026-11-02-x')
})

test('Eingabeprüfung nennt den ersten Fehler', () => {
  const valid = { company: 'B&O Service', customLabel: '', breakMinutes: '30', startTime: '09:30', endTime: '18:00', type: 'MIDDLE' }
  assert.equal(shiftInputError(valid), '')
  assert.match(shiftInputError({ ...valid, type: null }), /Schicht auswählen/)
  assert.match(shiftInputError({ ...valid, endTime: '25:00' }), /Start- und Endzeit/)
  assert.match(shiftInputError({ ...valid, breakMinutes: '600' }), /Pause/)
  assert.match(shiftInputError({ ...valid, breakMinutes: '-5' }), /Pause/)
  assert.equal(shiftInputError({ ...valid, company: 'DB Sicherheit', breakMinutes: 'egal' }), '')
  assert.match(shiftInputError({ ...valid, type: 'CUSTOM', customLabel: '  ' }), /Bezeichnung/)
})

test('gleiche Start- und Endzeit wird abgefangen, außer beim Notdienst', () => {
  const base = { company: 'B&O Service', customLabel: '', breakMinutes: '0', startTime: '08:00', endTime: '08:00' }
  assert.match(shiftInputError({ ...base, type: 'MIDDLE' }), /gleich/)
  assert.equal(shiftInputError({ ...base, type: 'EMERGENCY' }), '')
  assert.equal(shiftInputError({ ...base, type: 'VACATION', startTime: '', endTime: '' }), '')
})

test('Zeitraum liefert Tagesschlüssel, wahlweise ohne Wochenende', () => {
  assert.deepEqual(dateKeysInRange('2026-11-27', '2026-11-30'), ['2026-11-27', '2026-11-28', '2026-11-29', '2026-11-30'])
  assert.deepEqual(dateKeysInRange('2026-11-27', '2026-11-30', true), ['2026-11-27', '2026-11-30'])
  assert.deepEqual(dateKeysInRange('2026-11-30', '2026-11-27'), [])
  assert.deepEqual(dateKeysInRange('', '2026-11-27'), [])
  assert.equal(dateKeysInRange('2024-01-01', '2026-12-31').length, 500)
})

test('ersetzte Schichten: nur eigene Tageseinträge, nie bei eigenen Schichten', () => {
  const shifts = [
    { userId: 'u', docId: '2026-11-02', type: 'MORNING' },
    { userId: 'u', docId: '2026-11-03-abc', type: 'CUSTOM' },
    { userId: 'p', docId: '2026-11-02', type: 'LATE' },
  ]
  assert.deepEqual(shiftsReplacedBy(shifts, 'u', ['2026-11-02', '2026-11-03'], 'LATE').map((s) => s.docId), ['2026-11-02'])
  assert.deepEqual(shiftsReplacedBy(shifts, 'u', ['2026-11-02'], 'CUSTOM'), [])
})
