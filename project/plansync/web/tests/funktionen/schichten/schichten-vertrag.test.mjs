import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import test from 'node:test'
import { BO_MORNING_LABELS, SHIFT_META, SHIFT_OPTIONS, SHIFT_OPTION_GROUPS } from '../../../src/shift-config.js'
import { calculateShiftHours } from '../../../src/schedule-utils.js'

// Gemeinsamer Vertrag aus project/plansync/contracts/; dieselben Dateien
// prüfen Android und die Cloud Functions. Siehe project/plansync/docs/DATENFORMAT.md.
function vertrag(name) {
  const pfad = fileURLToPath(new URL(`../../../../contracts/${name}`, import.meta.url))
  return JSON.parse(readFileSync(pfad, 'utf8'))
}

const schichtarten = vertrag('schichtarten.json')
const arbeitszeit = vertrag('arbeitszeit-faelle.json')

test('SHIFT_META enthält genau die vertraglichen Schichtarten', () => {
  const erwartet = Object.fromEntries(schichtarten.typen.map((typ) => [typ.id, typ.bezeichnung]))
  const vorhanden = Object.fromEntries(Object.entries(SHIFT_META).map(([id, meta]) => [id, meta.label]))
  assert.deepEqual(vorhanden, erwartet)
})

test('jede Auswahl bildet auf eine vertragliche Schichtart ab', () => {
  const gueltig = new Set(schichtarten.typen.map((typ) => typ.id))
  for (const [unternehmen, optionen] of Object.entries(SHIFT_OPTIONS)) {
    for (const option of optionen) {
      const typ = option.type
      assert.ok(gueltig.has(typ), `${unternehmen}: unbekannte Schichtart ${typ}`)
    }
  }
})

test('Auswahlkennungen bilden wie vereinbart auf CUSTOM ab', () => {
  for (const [kennung, typ] of Object.entries(schichtarten.auswahlkennungen)) {
    if (kennung === 'hinweis') continue
    const option = Object.values(SHIFT_OPTIONS).flat().find((eintrag) => eintrag.id === kennung)
    assert.ok(option, `Auswahl ${kennung} fehlt in SHIFT_OPTIONS`)
    assert.equal(option.type, typ)
  }
})

test('Gruppierung nennt nur bekannte Kennungen', () => {
  const bekannt = new Set([
    ...schichtarten.typen.map((typ) => typ.id),
    ...Object.keys(schichtarten.auswahlkennungen).filter((key) => key !== 'hinweis'),
  ])
  for (const gruppe of SHIFT_OPTION_GROUPS) {
    for (const id of gruppe.ids) {
      assert.ok(bekannt.has(id), `unbekannte Kennung in Gruppe ${gruppe.kind}: ${id}`)
    }
  }
})

test('Arbeitszeit wird wie im Vertrag beschrieben gerechnet', () => {
  for (const fall of arbeitszeit.faelle) {
    const schicht = {
      type: fall.typ,
      startTimeEpoch: fall.startEpoch,
      endTimeEpoch: fall.endEpoch,
    }
    const stunden = calculateShiftHours(schicht, fall.unternehmen, 8)
    assert.ok(
      Math.abs(stunden - fall.erwarteteStunden) <= arbeitszeit.toleranzStunden,
      `${fall.name}: erwartet ${fall.erwarteteStunden}, berechnet ${stunden}`,
    )
  }
})

test('B&O-Frühschichten heißen wie im Vertrag und sind nach Beginn nummeriert', () => {
  assert.deepEqual(BO_MORNING_LABELS, schichtarten.unternehmensbezeichnungen['B&O Service'])
  const morning = SHIFT_OPTIONS['B&O Service'].filter((option) => option.type.startsWith('MORNING'))
  assert.deepEqual(morning.map((option) => option.label), morning.map((option) => BO_MORNING_LABELS[option.type]))
  const starts = morning.map((option) => option.start)
  assert.deepEqual(starts, [...starts].sort())
})
