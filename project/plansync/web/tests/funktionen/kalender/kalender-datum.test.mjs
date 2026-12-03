import test from 'node:test'
import assert from 'node:assert/strict'
import { buildMonthDays, keyFromEpoch, selectedDateRangeLabel, toEpoch } from '../../../src/date-utils.js'

test('liefert ausschließlich die tatsächlichen Tage des gewählten Monats', () => {
  const september = buildMonthDays(new Date(2026, 8, 1))
  assert.equal(september.length, 30)
  assert.equal(september[0].key, '2026-09-01')
  assert.equal(september[29].key, '2026-09-30')

  const august = buildMonthDays(new Date(2026, 7, 1))
  assert.equal(august.length, 31)
  assert.equal(august[0].key, '2026-08-01')
  assert.equal(august[30].key, '2026-08-31')
})

test('ordnet alle Monate unabhängig vom Starttag korrekt ins Wochenraster ein', () => {
  for (let month = 0; month < 12; month += 1) {
    const days = buildMonthDays(new Date(2026, month, 1))
    const firstRowDayCount = 8 - days[0].weekdayColumn
    days.forEach((day) => {
      const index = day.date.getDate() - 1
      assert.equal(day.weekdayColumn, ((day.date.getDay() + 6) % 7) + 1)
      assert.equal(day.isWeekEnd, day.date.getDay() === 0)
      assert.equal(day.needsTopBorder, index >= firstRowDayCount && index < 7)
    })
  }
})

test('liefert Feiertagsnamen innerhalb des gewählten Monats', () => {
  const october = buildMonthDays(new Date(2026, 9, 1))
  assert.equal(october.find((day) => day.key === '2026-10-03')?.holidayName, 'Tag der Deutschen Einheit')
})

test('formatiert eine Mehrfachauswahl als verständlichen Datumsbereich', () => {
  const label = selectedDateRangeLabel(new Set(['2026-07-15', '2026-07-13', '2026-07-14']))
  assert.match(label, /^13\. – 15\. Juli 2026$/)
})

test('bildet Nachtschichten korrekt auf den Folgetag ab', () => {
  const start = toEpoch('2026-07-15', '20:30')
  const end = toEpoch('2026-07-15', '06:30', true)
  assert.equal(keyFromEpoch(start), '2026-07-15')
  assert.equal(end - start, 10 * 60 * 60)
})
