import test from 'node:test'
import assert from 'node:assert/strict'
import { toEpoch } from '../../../src/date-utils.js'
import { calculateMonthSummary, calculateVacationSummary, wholeVacationDays } from '../../../src/summary-utils.js'

test('berechnet Monatswerte nur aus eigenen Schichten und trennt Zusatzschichten', () => {
  const shifts = [
    {
      userId: 'me',
      company: 'B&O Service',
      type: 'MORNING',
      startTimeEpoch: toEpoch('2026-07-13', '07:00'),
      endTimeEpoch: toEpoch('2026-07-13', '15:30'),
    },
    {
      userId: 'me',
      company: 'B&O Service',
      type: 'CUSTOM',
      additionalShift: true,
      startTimeEpoch: toEpoch('2026-07-14', '18:00'),
      endTimeEpoch: toEpoch('2026-07-14', '20:00'),
    },
    {
      userId: 'partner',
      userName: 'Alex',
      type: 'FREE',
      startTimeEpoch: toEpoch('2026-07-13', '00:00'),
      endTimeEpoch: toEpoch('2026-07-13', '00:00'),
    },
  ]
  const summary = calculateMonthSummary({
    authUid: 'me',
    company: 'B&O Service',
    members: [],
    month: new Date(2026, 6, 1),
    nowEpoch: toEpoch('2026-07-31', '23:59'),
    profile: { weeklyHours: 40, workingDaysPerWeek: 5 },
    shifts,
  })

  assert.equal(summary.ownCount, 2)
  assert.equal(summary.additionalCount, 1)
  assert.equal(summary.plannedHours, 8)
  assert.equal(summary.additionalHours, 2)
  assert.equal(summary.partnerLabel, 'Alex')
})

test('begrenzt Urlaubsangaben auf ganze, nichtnegative Tage', () => {
  assert.equal(wholeVacationDays(12.9), 12)
  assert.equal(wholeVacationDays(-4), 0)
  assert.equal(wholeVacationDays(40, 0, 30), 30)
})

test('zieht geplante Urlaubstage vom verfügbaren Kontingent ab', () => {
  const year = new Date().getFullYear()
  const vacation = {
    userId: 'me',
    type: 'VACATION',
    startTimeEpoch: toEpoch(`${year}-07-15`, '08:00'),
  }
  const summary = calculateVacationSummary({
    vacationDaysAnnual: 30,
    vacationDaysCarryover: 2,
    vacationDaysTakenBeforePlanSync: 0,
  }, [vacation], 'me')

  assert.equal(summary.totalAvailable, 32)
  assert.equal(summary.plannedVacationDays, 1)
  assert.equal(summary.remaining, 31)
})
