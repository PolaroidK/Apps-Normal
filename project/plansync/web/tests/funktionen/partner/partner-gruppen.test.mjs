import test from 'node:test'
import assert from 'node:assert/strict'
import { profileGroup, requireCurrentRequest, requireIdentifier, requireVisiblePlan, selectPartnerGroup } from '../../../src/partner-link-utils.js'

// Dieselben Fälle wie PartnerLinkPolicyTest.kt der Android-App.
const owner = 'bestehende-gruppe'
const guest = 'zweite-person'
const group = (id, members, hasSchedules = false) => ({ id, members: new Set(members), hasSchedules })
const shared = group(owner, [owner, guest])

test('umgekehrte Anfrage behält dieselbe Gruppe', () => {
  assert.equal(selectPartnerGroup(guest, owner, owner, owner, [shared]), owner)
  assert.equal(selectPartnerGroup(owner, guest, owner, owner, [shared]), owner)
})

test('nach beidseitigem Trennen wird die frühere Gruppe gefunden', () => {
  assert.equal(selectPartnerGroup(guest, owner, guest, owner, [shared]), owner)
  assert.equal(selectPartnerGroup(owner, guest, owner, guest, [shared]), owner)
})

test('aktive gemeinsame Gruppe gewinnt gegen eine veraltete zweite', () => {
  assert.equal(selectPartnerGroup(guest, owner, owner, owner, [shared, group(guest, [owner, guest])]), owner)
})

test('mehrdeutige frühere Gruppen wählen keine beliebige leere Gruppe', () => {
  assert.throws(() => selectPartnerGroup(guest, owner, guest, owner, [shared, group(guest, [owner, guest])]), /mehrere frühere Verbindungen/)
})

test('eine leere Fehlkopplung verdrängt nicht die einzige belegte Gruppe', () => {
  assert.equal(selectPartnerGroup(guest, owner, guest, owner, [group(owner, [owner, guest], true), group(guest, [owner, guest])]), owner)
})

test('erste Verbindung behält den Plan der annehmenden Person an ihrem Pfad', () => {
  assert.equal(selectPartnerGroup(owner, guest, owner, guest, []), owner)
})

test('eine fremde Partnerschaft wird nicht wiederverwendet', () => {
  assert.throws(() => selectPartnerGroup(owner, guest, owner, guest, [group(owner, [owner, 'andere-person'])]), /anderen Person/)
})

test('ein belegter Quellpfad wird nicht durch eine andere Gruppe ersetzt', () => {
  assert.throws(() => requireVisiblePlan(guest, owner, true), /getrennt/)
  requireVisiblePlan(owner, owner, true)
  requireVisiblePlan(guest, owner, false)
})

test('eine veraltete Annahme macht keine neuere Verbindung rückgängig', () => {
  assert.throws(() => requireCurrentRequest(guest, 'neuere-gruppe', owner), /früheren Verbindung/)
  requireCurrentRequest(guest, guest, owner)
  requireCurrentRequest(guest, owner, owner)
  requireCurrentRequest(null, 'beliebig', owner)
})

test('fehlende oder leere Profilgruppe nutzt den persönlichen Pfad', () => {
  assert.equal(profileGroup(guest, null), guest)
  assert.equal(profileGroup(guest, ''), guest)
  assert.equal(profileGroup(guest, '  '), guest)
  assert.equal(profileGroup(guest, owner), owner)
})

test('Kennungen ohne Pfadtrenner', () => {
  assert.equal(requireIdentifier('abc'), 'abc')
  assert.throws(() => requireIdentifier('a/b'), /ungültig/)
  assert.throws(() => requireIdentifier(''), /ungültig/)
  assert.throws(() => requireIdentifier(undefined), /ungültig/)
})
