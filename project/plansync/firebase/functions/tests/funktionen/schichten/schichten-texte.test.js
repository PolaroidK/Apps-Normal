const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const { describe, it } = require('node:test')
const schichten = require('../../../schichten')

// Gemeinsamer Vertrag aus dem Repository-dokumentenordner; dieselben Dateien
// prüfen Android und die Web-App. Siehe project/plansync/docs/DATENFORMAT.md.
const vertrag = JSON.parse(
  readFileSync(path.join(__dirname, '..', '..', '..', '..', '..', 'contracts', 'schichtarten.json'), 'utf8'),
)

describe('Schichtbezeichnungen', () => {
  it('stimmen mit dem gemeinsamen Vertrag überein', () => {
    const erwartet = Object.fromEntries(vertrag.typen.map((typ) => [typ.id, typ.bezeichnung]))
    assert.deepEqual(schichten.SCHICHT_BEZEICHNUNGEN, erwartet)
  })

  it('nutzen bei eigenem Text die freie Bezeichnung', () => {
    assert.equal(schichten.shiftLabel('CUSTOM', 'Rufbereitschaft'), 'Rufbereitschaft')
    assert.equal(schichten.shiftLabel('CUSTOM', ''), 'Eigener Text')
    assert.equal(schichten.shiftLabel('MORNING', 'wird ignoriert'), 'Früh')
  })

  it('fallen bei unbekannter Schichtart auf einen neutralen Text zurück', () => {
    assert.equal(schichten.shiftLabel('GIBT_ES_NICHT'), schichten.UNBEKANNTE_SCHICHT)
    assert.equal(schichten.shiftLabel(undefined), schichten.UNBEKANNTE_SCHICHT)
  })
})

describe('Beschriftung für Benachrichtigungen', () => {
  it('ergänzt den Notdienst nur, wenn er zusätzlich ist', () => {
    assert.equal(schichten.shiftNotificationLabel({ type: 'LATE', emergencyDuty: true }), 'Spät + Notdienst')
    assert.equal(schichten.shiftNotificationLabel({ type: 'EMERGENCY', emergencyDuty: true }), 'Notdienst')
    assert.equal(schichten.shiftNotificationLabel({ type: 'LATE' }), 'Spät')
  })

  it('verkraftet eine fehlende Schicht', () => {
    assert.equal(schichten.shiftNotificationLabel(), schichten.UNBEKANNTE_SCHICHT)
  })
})

describe('Monatsüberschrift', () => {
  it('nennt Monat und Jahr auf Deutsch', () => {
    assert.equal(schichten.monthTitle('2026-07-15'), 'Juli 2026')
  })

  it('bleibt bei unbrauchbarem Datum verständlich', () => {
    assert.equal(schichten.monthTitle(''), 'den gewählten Monat')
    assert.equal(schichten.monthTitle('kaputt'), 'den gewählten Monat')
  })
})

it('benennt B&O-Frühschichten und flexible Abwesenheiten konsistent', () => {
  assert.deepEqual(schichten.BO_FRUEHSCHICHTEN, vertrag.unternehmensbezeichnungen['B&O Service'])
  assert.equal(schichten.shiftLabel('MORNING_4', '', 'B&O Service'), 'Früh')
  assert.equal(schichten.shiftLabel('MORNING_3', '', 'B&O Service'), 'Früh 2')
  assert.equal(schichten.shiftLabel('MORNING', '', 'B&O Service'), 'Früh 3')
  assert.equal(schichten.shiftLabel('MORNING_2', '', 'B&O Service'), 'Früh 4')
  assert.equal(schichten.shiftLabel('MORNING_4', '', 'DB Sicherheit'), 'Früh 4')
  assert.equal(schichten.shiftLabel('MORNING', '', 'DB Sicherheit'), 'Früh')
  assert.equal(schichten.shiftNotificationLabel({type:'VACATION',customLabel:'Auszeit',company:'Musterteam'}), 'Auszeit')
})
