import { useState } from 'react'
import DashboardHeader from '../../../src/components/DashboardHeader.jsx'
import CalendarView from '../../../src/components/CalendarView.jsx'
import { buildMonthDays, toEpoch } from '../../../src/date-utils.js'
import { BO_SERVICE } from '../../../src/company-utils.js'
import { calculateMonthSummary } from '../../../src/summary-utils.js'

const noop = () => {}
const members = [{ uid: 'leon', displayName: 'Leon' }]
const kinds = ['MORNING_4', 'LATE', 'FREE', 'VACATION', 'EMERGENCY', 'SICK']

/** Echte Darstellungskomponenten mit festen Beispieldaten, ohne Datenschicht. */
export default function Preview() {
  const [month, setMonth] = useState(new Date(2026, 10, 1))
  const [selectedDates, setSelectedDates] = useState(new Set(['2026-11-16']))
  const days = buildMonthDays(month).map(day => ({ ...day, isToday: false }))
  const shiftsByDate = new Map(days.map((day, index) => [day.key,
    ['mara', 'leon'].filter((_, person) => (index + person) % 6 !== 0).map((uid, person) => ({
      id: `${uid}-${day.key}`, userId: uid, userName: uid === 'mara' ? 'Mara' : 'Leon', company: BO_SERVICE,
      type: kinds[(index + person * 2) % kinds.length], homeOffice: index % 4 === 0,
      startTimeEpoch: toEpoch(day.key, '06:00'), endTimeEpoch: toEpoch(day.key, '14:30'),
    })),
  ]))
  const monthSummary = calculateMonthSummary({
    authUid: 'mara', company: BO_SERVICE, members, month,
    nowEpoch: toEpoch('2026-12-01', '00:00'),
    profile: { weeklyHours: 40, workingDaysPerWeek: 5 },
    shifts: [...shiftsByDate.values()].flat(),
  })

  return (
    <main className="app-shell">
      <DashboardHeader company={BO_SERVICE} displayName="Mara" onOpenProfile={noop}
        monthSummary={monthSummary}
        vacationSummary={{ year: 2026, remaining: 12, used: 18, totalAvailable: 30 }} />
      <CalendarView authUid="mara" displayName="Mara" members={members} month={month} onMonthChange={setMonth}
        days={days} selectedDates={selectedDates} shiftsByDate={shiftsByDate} planLabel="Schicht planen"
        onToggleDate={key => setSelectedDates(new Set([key]))} onEditShift={noop} onExport={noop}
        onOpenEditor={noop} onOpenShiftMenu={noop} />
      <footer className="app-footer"><span>Impressum</span><span>Datenschutz</span></footer>
    </main>
  )
}
